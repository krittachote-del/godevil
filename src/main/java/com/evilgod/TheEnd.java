package com.evilgod;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;

/** Scythe Z: every creature loaded in this dimension reaches its end. */
@Mod.EventBusSubscriber(modid = EvilGod.ID)
public class TheEnd {
    public static final int END = 15; // effect id
    private static final Map<EntityType<?>, Long> BANNED = new HashMap<>(); // no respawning for 10 s
    private static EntityDataAccessor<Float> healthId;

    static void ban(EntityType<?> type, ServerLevel level) { BANNED.put(type, level.getGameTime() + 200); }

    static void unban() { BANNED.clear(); }

    public static boolean cast(ServerPlayer p) {
        if (!Skills.isDemon(p) || !p.hasPermissions(2)) {
            p.displayClientMessage(Component.translatable("msg.evilgod.need"), true);
            return false;
        }
        if (Skills.isBusy(p)) return false;
        ServerLevel level = p.serverLevel();
        Skills.busy(p, 100);
        for (Entity e : find(level, p)) Dominion.hold(e, 52); // everything stops first
        Net.CH.send(PacketDistributor.DIMENSION.with(level::dimension),
                new Net.Fx(END, p.getId(), p.getX(), p.getY(), p.getZ(), p.getYRot(), 0));
        sound(p, SoundEvents.END_PORTAL_SPAWN, 4F, 0.5F);
        Skills.later(50, () -> {
            int count = sweep(level, p);
            for (ServerPlayer other : new ArrayList<>(level.players()))
                if (other != p && other.isAlive() && !other.isSpectator()) {
                    Death.reap(p, other);
                    count++;
                }
            sound(p, SoundEvents.WARDEN_SONIC_BOOM, 4F, 0.4F);
            p.server.getPlayerList().broadcastSystemMessage(Glitch.text("[ERROR] THE END : " + count, 9), false);
            for (int t = 10; t <= 100; t += 10) Skills.later(t, () -> sweep(level, p)); // catch any that come back
        });
        return true;
    }

    private static List<Entity> find(ServerLevel level, ServerPlayer owner) {
        List<Entity> list = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e == null || e == owner || e instanceof Player || e instanceof ArmorStand) continue;
            // also catches modded bosses that are not LivingEntity
            if (e instanceof LivingEntity || e.getType().getCategory() != MobCategory.MISC) list.add(e);
        }
        return list;
    }

    private static int sweep(ServerLevel level, ServerPlayer owner) {
        List<Entity> all = find(level, owner);
        for (Entity e : all) {
            BANNED.put(e.getType(), level.getGameTime() + 200);
            erase(e);
        }
        return all.size();
    }

    /** setRemoved is final, so a boss class cannot override it the way it can hurt, die, kill or remove. */
    static void erase(Entity e) {
        e.setInvulnerable(false);
        if (e instanceof LivingEntity living) {
            living.removeAllEffects();
            zeroHealth(living);
        }
        if (e instanceof EnderDragon dragon) dragon.kill(); // keeps the dragon fight and portal working
        e.setRemoved(Entity.RemovalReason.KILLED);
        e.invalidateCaps();
    }

    /** Writes the synced health value directly, past any overridden setHealth. */
    @SuppressWarnings("unchecked")
    private static void zeroHealth(LivingEntity e) {
        try {
            if (healthId == null)
                for (Field f : LivingEntity.class.getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers()) || f.getType() != EntityDataAccessor.class) continue;
                    f.setAccessible(true);
                    EntityDataAccessor<?> a = (EntityDataAccessor<?>) f.get(null);
                    if (a.getSerializer() == EntityDataSerializers.FLOAT) healthId = (EntityDataAccessor<Float>) a;
                }
            if (healthId != null) e.getEntityData().set(healthId, 0F);
        } catch (Exception ignored) {
        }
    }

    private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void join(EntityJoinLevelEvent ev) {
        if (ev.getLevel().isClientSide() || ev.loadedFromDisk() || ev.getEntity() instanceof Player || Realm.ours) return;
        Long until = BANNED.get(ev.getEntity().getType());
        if (until != null && ev.getLevel().getGameTime() < until) ev.setCanceled(true);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) { BANNED.clear(); }
}
