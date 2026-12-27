package com.evilgod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import java.util.*;

/** The void dimension: the red rift that leads there, and the prison for banished creatures. */
@Mod.EventBusSubscriber(modid = EvilGod.ID)
public class Realm {
    public static final ResourceKey<Level> VOID = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(EvilGod.ID, "void"));
    public static final int RIFT = 16, BANISH = 17; // effect ids
    private static final Map<UUID, Rift> RIFTS = new HashMap<>();
    private static final Map<UUID, Vec3> LAST = new HashMap<>();
    private static final List<Suck> SUCKS = new ArrayList<>();
    private static final int RANGE = 32;
    static boolean ours; // true while we are the ones adding an entity
    private static int generation;

    private record Suck(ServerLevel level, Vec3 mouth, List<Entity> caught, List<Vec3> origins, int[] age) {}

    private static final class Rift {
        final ServerLevel level; final Vec3 pos; final float yaw; int age; double lastSide = -3;
        Rift(ServerLevel level, Vec3 pos, float yaw) { this.level = level; this.pos = pos; this.yaw = yaw; }
    }

    private static CompoundTag tag(Entity e) { return e instanceof Player p ? Skills.data(p) : e.getPersistentData(); }

    public static boolean prisoner(Entity e) {
        CompoundTag t = e instanceof Player
                ? e.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(EvilGod.ID)
                : e.getPersistentData();
        return t.contains("prison");
    }

    private static Vec3 forward(float yaw) {
        return new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD));
    }

    private static void fx(ServerLevel level, int type, int caster, Vec3 at, float yaw, int extra) {
        Net.CH.send(PacketDistributor.DIMENSION.with(level::dimension), new Net.Fx(type, caster, at.x, at.y, at.z, yaw, extra));
    }

    private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
    }

    // ---- the rift: open or close it, then walk through ----
    public static void toggle(ServerPlayer p) {
        boolean inside = p.level().dimension() == VOID;
        if (prisoner(p)) return;
        if (!inside && Skills.form(p) < 3) { // inside, the way out always works
            p.displayClientMessage(Component.translatable("msg.evilgod.riftneed"), true);
            return;
        }
        if (close(p.getUUID(), p.getId())) return;
        if (p.server.getLevel(VOID) == null) {
            p.displayClientMessage(Component.translatable("msg.evilgod.novoid"), true);
            return;
        }
        Vec3 at = p.position().add(forward(p.getYRot()).scale(3));
        RIFTS.put(p.getUUID(), new Rift(p.serverLevel(), at, p.getYRot()));
        fx(p.serverLevel(), RIFT, p.getId(), at, p.getYRot(), 0);
        sound(p, SoundEvents.END_PORTAL_SPAWN, 2F, 1.7F);
    }

    private static boolean close(UUID owner, int casterId) {
        Rift r = RIFTS.remove(owner);
        if (r == null) return false;
        fx(r.level, RIFT, casterId, r.pos, r.yaw, 1);
        return true;
    }

    private static void tickRifts(MinecraftServer server) {
        for (UUID id : new ArrayList<>(RIFTS.keySet())) {
            Rift r = RIFTS.get(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (++r.age > 400 || p == null || p.level() != r.level) {
                close(id, p == null ? -1 : p.getId());
                continue;
            }
            Vec3 f = forward(r.yaw), rel = p.position().subtract(r.pos);
            double depth = rel.x * f.x + rel.z * f.z, side = Math.abs(rel.x * -f.z + rel.z * f.x);
            boolean through = side < 1.3 && rel.y > -1.5 && rel.y < 2.5 && (Math.abs(depth) < 0.7 || depth * r.lastSide < 0);
            r.lastSide = depth;
            if (through && r.age > 14) {
                close(id, p.getId());
                pass(p, r.pos.subtract(f.scale(1.5)));
            }
        }
    }

    private static void pass(ServerPlayer p, Vec3 doorstep) {
        sound(p, SoundEvents.PORTAL_TRAVEL, 0.5F, 1.6F);
        if (p.level().dimension() == VOID) {
            goHome(p);
            return;
        }
        ServerLevel realm = p.server.getLevel(VOID);
        CompoundTag back = new CompoundTag();
        back.putString("dim", p.level().dimension().location().toString());
        back.putDouble("x", doorstep.x);
        back.putDouble("y", doorstep.y);
        back.putDouble("z", doorstep.z);
        Skills.data(p).put("back", back);
        p.teleportTo(realm, 0.5, 1, 0.5, Set.of(), 0, 0);
    }

    private static ServerLevel levelOf(MinecraftServer server, String id) {
        ServerLevel level = id.isEmpty() ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(id)));
        return level == null || level.dimension() == VOID ? null : level;
    }

    private static void teleportBack(Entity e, CompoundTag back) {
        MinecraftServer server = e.getServer();
        ServerLevel level = levelOf(server, back.getString("dim"));
        if (level != null) {
            e.teleportTo(level, back.getDouble("x"), back.getDouble("y"), back.getDouble("z"), Set.of(), e.getYRot(), e.getXRot());
        } else {
            BlockPos spawn = server.overworld().getSharedSpawnPos();
            e.teleportTo(server.overworld(), spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, Set.of(), e.getYRot(), e.getXRot());
        }
    }

    /** Sends a player who is visiting (not imprisoned) back out of the void. */
    public static void goHome(ServerPlayer p) {
        if (p.level().dimension() == VOID && !prisoner(p)) teleportBack(p, Skills.data(p).getCompound("back"));
    }

    // ---- banishment: everything nearby is dragged into the tear ----
    public static void banish(ServerPlayer p) {
        if (Skills.form(p) < 3) {
            p.displayClientMessage(Component.translatable("msg.evilgod.riftneed"), true);
            return;
        }
        if (p.server.getLevel(VOID) == null) {
            p.displayClientMessage(Component.translatable("msg.evilgod.novoid"), true);
            return;
        }
        ServerLevel level = p.serverLevel();
        Vec3 here = p.position();
        List<Entity> caught = new ArrayList<>();
        List<Vec3> origins = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e == null || e == p || e.isSpectator() || e instanceof ArmorStand || prisoner(e)) continue;
            if (!(e instanceof LivingEntity || e.getType().getCategory() != MobCategory.MISC)) continue;
            if (e instanceof Player other && (Skills.isDemon(other) || !p.hasPermissions(2)
                    || p.server.isSingleplayerOwner(other.getGameProfile()))) continue;
            AABB b = e.getBoundingBox(); // measured to the body, so giants count from their edge
            double dx = Math.max(0, Math.max(b.minX - here.x, here.x - b.maxX));
            double dz = Math.max(0, Math.max(b.minZ - here.z, here.z - b.maxZ));
            double dy = Math.max(0, Math.max(b.minY - here.y, here.y - b.maxY));
            if (dx * dx + dy * dy + dz * dz > RANGE * RANGE) continue;
            caught.add(e);
            origins.add(e.position());
        }
        if (caught.isEmpty()) {
            p.displayClientMessage(Component.translatable("msg.evilgod.nobody"), true);
            return;
        }
        Vec3 mouth = here.add(forward(p.getYRot()).scale(6)).add(0, 2.5, 0);
        Skills.busy(p, 60);
        for (Entity e : caught)
            if (e instanceof LivingEntity && !(e instanceof Player)) Dominion.hold(e, 33);
        fx(level, BANISH, p.getId(), mouth, p.getYRot(), RANGE);
        sound(p, SoundEvents.END_PORTAL_SPAWN, 3F, 0.5F);
        SUCKS.add(new Suck(level, mouth, caught, origins, new int[1]));
    }

    private static boolean tickSuck(Suck s) {
        int age = ++s.age()[0];
        if (age <= 32) {
            double pull = age * 0.006;
            for (Entity e : s.caught()) {
                if (e.isRemoved()) continue;
                Vec3 to = s.mouth().subtract(e.position());
                if (e instanceof ServerPlayer) {
                    e.setDeltaMovement(to.scale(pull));
                    e.hurtMarked = true;
                } else e.setPos(e.getX() + to.x * pull, e.getY() + to.y * pull, e.getZ() + to.z * pull);
            }
            return false;
        }
        Set<EntityType<?>> types = new HashSet<>();
        int count = 0;
        for (int i = 0; i < s.caught().size(); i++) {
            Entity e = s.caught().get(i);
            if (!(e instanceof Player)) types.add(e.getType());
            if (imprison(e, s.origins().get(i), s.level())) count++;
        }
        chase(s.level(), s.mouth(), types);
        s.level().getServer().getPlayerList().broadcastSystemMessage(Component.translatable("msg.evilgod.banished", count), false);
        return true;
    }

    /** Bosses that put themselves back are removed again for the next 10 seconds. */
    private static void chase(ServerLevel level, Vec3 mouth, Set<EntityType<?>> types) {
        int wave = generation;
        for (int delay : new int[]{2, 10, 30, 80, 200})
            Skills.later(delay, () -> {
                if (wave != generation) return;
                List<Entity> back = new ArrayList<>();
                for (Entity e : level.getAllEntities())
                    if (e != null && !(e instanceof Player) && types.contains(e.getType()) && e.position().distanceToSqr(mouth) < 4096)
                        back.add(e);
                back.forEach(Realm::vanish);
            });
    }

    private static boolean imprison(Entity target, Vec3 origin, ServerLevel from) {
        Dominion.release(target);
        if (target.isRemoved() || prisoner(target)) return false;
        CompoundTag prison = new CompoundTag();
        prison.putString("dim", from.dimension().location().toString());
        prison.putDouble("x", origin.x);
        prison.putDouble("y", origin.y);
        prison.putDouble("z", origin.z);
        prison.putDouble("cx", Math.random() * 32 - 16);
        prison.putDouble("cz", 8 + Math.random() * 24);
        if (target instanceof ServerPlayer other) {
            prison.putInt("mode", other.gameMode.getGameModeForPlayer().getId());
            tag(other).put("prison", prison);
            lockUp(other);
            return true;
        }
        if (target instanceof Mob mob) prison.putBoolean("noai", mob.isNoAi());
        TheEnd.ban(target.getType(), from);
        move(target, from.getServer().getLevel(VOID), prison.getDouble("cx"), 1, prison.getDouble("cz"), prison);
        return true;
    }

    /**
     * Saves the creature, removes the original for good and rebuilds it elsewhere. It never calls the
     * entity's own teleport or change-dimension methods, which boss mods override.
     */
    private static Entity move(Entity e, ServerLevel to, double x, double y, double z, CompoundTag prison) {
        EntityType<?> type = e.getType();
        CompoundTag nbt = new CompoundTag();
        try {
            e.stopRiding();
            e.ejectPassengers();
            if (prison != null) e.getPersistentData().put("prison", prison);
            else e.getPersistentData().remove("prison");
            if (!e.saveAsPassenger(nbt)) nbt = new CompoundTag();
        } catch (Throwable broken) {
            nbt = new CompoundTag();
        }
        vanish(e);
        try {
            Entity copy = nbt.contains("id") ? EntityType.loadEntityRecursive(nbt, to, loaded -> loaded) : null;
            if (copy == null) copy = type.create(to);
            if (copy == null) return null;
            if (prison != null) copy.getPersistentData().put("prison", prison);
            else copy.getPersistentData().remove("prison");
            copy.moveTo(x, y, z, copy.getYRot(), copy.getXRot());
            copy.setDeltaMovement(Vec3.ZERO);
            copy.fallDistance = 0;
            if (copy instanceof Mob mob) {
                mob.setPersistenceRequired();
                if (prison != null) mob.setNoAi(true);
            }
            int cx = Mth.floor(x) >> 4, cz = Mth.floor(z) >> 4;
            if (prison != null) to.setChunkForced(cx, cz, true); // keeps prisoners loaded
            to.getChunk(cx, cz);
            ours = true;
            if (!to.addFreshEntity(copy)) {
                copy.setUUID(UUID.randomUUID());
                to.addFreshEntity(copy);
            }
            return copy;
        } catch (Throwable broken) {
            broken.printStackTrace();
            return null;
        } finally {
            ours = false;
        }
    }

    /** Removes on the server and tells clients to drop it, so no ghost stays behind. */
    private static void vanish(Entity e) {
        if (!(e.level() instanceof ServerLevel from)) return;
        ClientboundRemoveEntitiesPacket gone = new ClientboundRemoveEntitiesPacket(e.getId());
        e.setRemoved(Entity.RemovalReason.DISCARDED);
        e.invalidateCaps();
        for (ServerPlayer p : from.players()) p.connection.send(gone);
    }

    private static void drag(Entity e) {
        if (e.isRemoved() || !prisoner(e) || e.level().dimension() == VOID) return;
        ServerLevel realm = e.getServer().getLevel(VOID);
        if (realm == null) return;
        if (realm.getEntity(e.getUUID()) != null) {
            vanish(e); // a leftover of one already imprisoned
            return;
        }
        CompoundTag prison = e.getPersistentData().getCompound("prison");
        move(e, realm, prison.getDouble("cx"), 1, prison.getDouble("cz"), prison);
    }

    private static void lockUp(Entity e) {
        if (e.isRemoved() || !prisoner(e) || e.level().dimension() == VOID) return;
        ServerLevel realm = e.getServer().getLevel(VOID);
        if (realm == null) return;
        CompoundTag prison = tag(e).getCompound("prison");
        LAST.remove(e.getUUID());
        e.teleportTo(realm, prison.getDouble("cx"), 1, prison.getDouble("cz"), Set.of(), 180, 0);
    }

    private static void free(Entity e) {
        CompoundTag prison = tag(e).getCompound("prison").copy();
        LAST.remove(e.getUUID());
        if (e instanceof ServerPlayer p) {
            tag(p).remove("prison");
            p.setGameMode(GameType.byId(prison.getInt("mode")));
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            p.removeEffect(MobEffects.JUMP);
            teleportBack(p, prison);
            return;
        }
        ServerLevel back = levelOf(e.getServer(), prison.getString("dim"));
        if (back == null) back = e.getServer().overworld();
        Entity copy = move(e, back, prison.getDouble("x"), prison.getDouble("y"), prison.getDouble("z"), null);
        if (copy instanceof Mob mob) mob.setNoAi(prison.getBoolean("noai"));
    }

    /** "all" frees online players and every loaded creature; a name frees that player. */
    public static int release(MinecraftServer server, String who) {
        boolean all = who.equalsIgnoreCase("all");
        generation++;
        TheEnd.unban();
        List<Entity> found = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (prisoner(p) && (all || p.getGameProfile().getName().equalsIgnoreCase(who))) found.add(p);
        if (all)
            for (ServerLevel level : server.getAllLevels())
                for (Entity e : level.getAllEntities())
                    if (e != null && !(e instanceof Player) && prisoner(e)) found.add(e);
        found.forEach(Realm::free);
        return found.size();
    }

    // ---- the rules of the void ----
    @SubscribeEvent
    public static void livingTick(LivingEvent.LivingTickEvent ev) {
        Entity e = ev.getEntity();
        if (e.level().isClientSide || e instanceof Player || !prisoner(e)) return;
        ev.setCanceled(true); // inert wherever it is
        if (e.level().dimension() != VOID) Skills.later(1, () -> drag(e));
    }

    /** Nothing new appears in the void, including minions summoned by imprisoned bosses. */
    @SubscribeEvent
    public static void spawning(EntityJoinLevelEvent ev) {
        if (!ours && !ev.loadedFromDisk() && !ev.getLevel().isClientSide() && ev.getLevel().dimension() == VOID
                && ev.getEntity() instanceof Mob) ev.setCanceled(true);
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || !(ev.player instanceof ServerPlayer p) || !p.isAlive() || !prisoner(p)) return;
        if (p.level().dimension() != VOID) {
            lockUp(p);
            return;
        }
        if (p.gameMode.getGameModeForPlayer() != GameType.ADVENTURE) p.setGameMode(GameType.ADVENTURE);
        if (p.getAbilities().mayfly || p.getAbilities().flying) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }
        if (p.isFallFlying()) p.stopFallFlying();
        p.stopRiding();
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 9, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.JUMP, 40, 200, false, false)); // this high a level stops jumping
        p.getFoodData().setFoodLevel(20);
        Vec3 last = LAST.get(p.getUUID());
        if (last != null && p.position().distanceToSqr(last) > 1) p.teleportTo(last.x, last.y, last.z);
        else LAST.put(p.getUUID(), p.position());
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END) return;
        if (!RIFTS.isEmpty()) tickRifts(ev.getServer());
        SUCKS.removeIf(Realm::tickSuck);
        ServerLevel realm = ev.getServer().getLevel(VOID);
        if (realm == null) return;
        List<Entity> held = new ArrayList<>();
        for (Entity e : realm.getAllEntities())
            if (e != null && !(e instanceof Player) && prisoner(e)) held.add(e);
        for (Entity e : held) { // pinned in place, whatever their own code tries to do
            CompoundTag prison = e.getPersistentData().getCompound("prison");
            double x = prison.getDouble("cx"), z = prison.getDouble("cz");
            e.setDeltaMovement(Vec3.ZERO);
            if (e.distanceToSqr(x, 1, z) > 0.25) e.setPos(x, 1, z);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void teleport(EntityTeleportEvent ev) {
        Entity e = ev.getEntity();
        if (e.level().isClientSide) return;
        boolean visitor = e instanceof ServerPlayer p && Skills.isDemon(p);
        if (prisoner(e) || e.level().dimension() == VOID && !visitor) ev.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void travel(EntityTravelToDimensionEvent ev) {
        if (prisoner(ev.getEntity()) && ev.getDimension() != VOID) ev.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hurt(LivingAttackEvent ev) {
        Entity attacker = ev.getSource().getEntity();
        if (prisoner(ev.getEntity()) || attacker != null && prisoner(attacker)) ev.setCanceled(true);
    }

    @SubscribeEvent
    public static void attack(AttackEntityEvent ev) { if (prisoner(ev.getEntity())) ev.setCanceled(true); }

    @SubscribeEvent
    public static void useItem(LivingEntityUseItemEvent.Start ev) { if (prisoner(ev.getEntity())) ev.setCanceled(true); }

    @SubscribeEvent
    public static void rightItem(PlayerInteractEvent.RightClickItem ev) { if (prisoner(ev.getEntity())) ev.setCanceled(true); }

    @SubscribeEvent
    public static void rightBlock(PlayerInteractEvent.RightClickBlock ev) { if (prisoner(ev.getEntity())) ev.setCanceled(true); }

    @SubscribeEvent
    public static void rightEntity(PlayerInteractEvent.EntityInteract ev) { if (prisoner(ev.getEntity())) ev.setCanceled(true); }

    @SubscribeEvent
    public static void breaking(BlockEvent.BreakEvent ev) {
        if (ev.getPlayer().level().dimension() == VOID) ev.setCanceled(true);
    }

    @SubscribeEvent
    public static void placing(BlockEvent.EntityPlaceEvent ev) {
        if (ev.getLevel() instanceof Level l && l.dimension() == VOID) ev.setCanceled(true);
    }

    @SubscribeEvent
    public static void explosion(ExplosionEvent.Start ev) { if (ev.getLevel().dimension() == VOID) ev.setCanceled(true); }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent ev) { RIFTS.clear(); LAST.clear(); SUCKS.clear(); }
}
