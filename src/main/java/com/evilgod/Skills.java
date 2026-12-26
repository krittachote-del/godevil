package com.evilgod;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.entity.PartEntity;
import java.util.*;

public class Skills {
    public static final int SUMMON = 0, LUCIFER = 1, HALF = 2, FULL = 3, CLAIM = 4;

    private static final UUID HEALTH = UUID.fromString("7d1c9a52-4a0e-4c55-9b7b-2f3e5a1d9c10");
    private static final Map<UUID, Long> BUSY = new HashMap<>();
    private static final Map<UUID, Long> CLAIMS = new HashMap<>();
    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Erase> ERASES = new ArrayList<>();

    private static final class Task {
        int delay; final Runnable run;
        Task(int delay, Runnable run) { this.delay = delay; this.run = run; }
    }

    public static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag kept = root.getCompound(Player.PERSISTED_NBT_TAG);
        root.put(Player.PERSISTED_NBT_TAG, kept);
        CompoundTag d = kept.getCompound(EvilGod.ID);
        kept.put(EvilGod.ID, d);
        return d;
    }

    public static boolean isDemon(Player p) { return data(p).getBoolean("demon"); }
    public static int form(Player p) { return data(p).getInt("form"); }
    private static int radius(Player p) { return data(p).contains("radius") ? data(p).getInt("radius") : 40; }

    public static boolean immortal(Player p) {
        return isDemon(p) && !Death.doomed(p) && (form(p) >= 2 || BUSY.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime());
    }

    public static void busy(Player p, int ticks) { BUSY.put(p.getUUID(), p.level().getGameTime() + ticks); }

    public static boolean isBusy(Player p) { return BUSY.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime(); }

    public static void later(int ticks, Runnable r) { TASKS.add(new Task(ticks, r)); }

    public static void tick() {
        List<Task> due = new ArrayList<>();
        for (Task t : TASKS) if (--t.delay <= 0) due.add(t);
        TASKS.removeAll(due);
        due.forEach(t -> t.run.run());
        ERASES.removeIf(Erase::tick);
    }

    public static void clear() { TASKS.clear(); ERASES.clear(); BUSY.clear(); CLAIMS.clear(); Arts.clear(); }

    public static void sync(ServerPlayer p) { Net.toTracking(p, new Net.State(p.getId(), isDemon(p), form(p))); }

    private static void fx(ServerPlayer p, int type, int extra) {
        Net.toTracking(p, new Net.Fx(type, p.getId(), p.getX(), p.getY(), p.getZ(), p.getYRot(), extra));
    }

    private static void sound(ServerPlayer p, SoundEvent s, float vol, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, vol, pitch);
    }

    public static void enable(ServerPlayer p) {
        data(p).putBoolean("demon", true);
        health(p);
        sync(p);
        sound(p, SoundEvents.WITHER_SPAWN, 0.6F, 0.6F);
        p.sendSystemMessage(Component.translatable("msg.evilgod.on"));
    }

    public static void disable(ServerPlayer p) {
        Realm.goHome(p);
        data(p).putBoolean("demon", false);
        data(p).putInt("form", 0);
        BUSY.remove(p.getUUID());
        CLAIMS.remove(p.getUUID());
        clearPowers(p);
        AttributeInstance max = p.getAttribute(Attributes.MAX_HEALTH);
        if (max != null) max.removeModifier(HEALTH);
        p.setHealth(Math.min(p.getHealth(), p.getMaxHealth()));
        sync(p);
        p.sendSystemMessage(Component.translatable("msg.evilgod.off"));
    }

    /** Demon players start with 100 HP. */
    public static void health(ServerPlayer p) {
        AttributeInstance max = p.getAttribute(Attributes.MAX_HEALTH);
        if (max == null) return;
        max.removeModifier(HEALTH);
        max.addPermanentModifier(new AttributeModifier(HEALTH, "evilgod health", 100 - max.getBaseValue(),
                AttributeModifier.Operation.ADDITION));
        p.setHealth(p.getMaxHealth());
    }

    private static void clearPowers(ServerPlayer p) {
        for (MobEffect e : new MobEffect[]{MobEffects.DAMAGE_BOOST, MobEffects.MOVEMENT_SPEED, MobEffects.DAMAGE_RESISTANCE, MobEffects.NIGHT_VISION})
            p.removeEffect(e);
        if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }
    }

    /** Back to the human shape; still a demon, so the wheel keeps working. */
    private static void revert(ServerPlayer p, long now) {
        if (form(p) == 0 || BUSY.getOrDefault(p.getUUID(), 0L) > now) return;
        CLAIMS.remove(p.getUUID());
        clearPowers(p);
        data(p).putInt("form", 0);
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false));
        p.setHealth(p.getMaxHealth());
        sync(p);
        sound(p, SoundEvents.BEACON_ACTIVATE, 1F, 1.5F);
        p.displayClientMessage(Component.translatable("msg.evilgod.reverted"), true);
    }

    private static void setForm(ServerPlayer p, int form) {
        if (p.isRemoved() || !isDemon(p)) return;
        data(p).putInt("form", form);
        if (form >= 2) p.setHealth(p.getMaxHealth());
        sync(p);
    }

    public static void action(ServerPlayer p, int skill) {
        if (skill == -3) { Death.morph(p); return; }
        if (skill >= 10) { Arts.use(p, skill - 10); return; } // sword arts only need the sword
        if (!isDemon(p) || p.isSpectator() || !p.isAlive()) return;
        long now = p.level().getGameTime();
        UUID id = p.getUUID();
        if (skill == -1) { claim(p, now); return; }
        if (skill == -2) { revert(p, now); return; }
        if (BUSY.getOrDefault(id, 0L) > now) return;
        switch (skill) {
            case SUMMON -> {
                BUSY.put(id, now + 120);
                CLAIMS.put(id, now + 100);
                fx(p, SUMMON, 0);
                sound(p, SoundEvents.END_PORTAL_SPAWN, 0.8F, 0.6F);
                later(45, () -> sound(p, SoundEvents.BEACON_ACTIVATE, 1F, 0.5F));
            }
            case LUCIFER -> {
                int r = radius(p);
                boolean blocks = !data(p).getBoolean("noBlocks");
                BUSY.put(id, now + 180 + r);
                fx(p, LUCIFER, r);
                sound(p, SoundEvents.WITHER_SPAWN, 2F, 0.5F);
                later(70, () -> sound(p, SoundEvents.ENDER_DRAGON_GROWL, 3F, 0.5F));
                ServerLevel level = p.serverLevel();
                BlockPos center = p.blockPosition();
                later(160, () -> {
                    sound(p, SoundEvents.WARDEN_SONIC_BOOM, 3F, 0.5F);
                    ERASES.add(new Erase(level, center, id, r, blocks));
                });
            }
            case HALF -> {
                if (form(p) >= 2) { p.displayClientMessage(Component.translatable("msg.evilgod.already"), true); return; }
                BUSY.put(id, now + 110);
                fx(p, HALF, 0);
                sound(p, SoundEvents.PORTAL_TRIGGER, 0.7F, 0.6F);
                later(30, () -> { setForm(p, 2); sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 2F, 0.6F); });
            }
            case FULL -> {
                if (form(p) >= 3) { p.displayClientMessage(Component.translatable("msg.evilgod.already"), true); return; }
                BUSY.put(id, now + 170);
                fx(p, FULL, 0);
                sound(p, SoundEvents.END_PORTAL_SPAWN, 2F, 0.5F);
                later(60, () -> sound(p, SoundEvents.ENDER_DRAGON_GROWL, 2F, 0.4F));
                later(90, () -> { setForm(p, 3); sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 3F, 0.5F); });
            }
            case 4, 5, 6 -> Dominion.use(p, skill - 4);
            case 7 -> Realm.toggle(p);
            case 8 -> Realm.banish(p);
            default -> {}
        }
    }

    private static void claim(ServerPlayer p, long now) {
        Long ready = CLAIMS.get(p.getUUID());
        if (ready == null || now < ready) return;
        CLAIMS.remove(p.getUUID());
        if (now > ready + 1200) return;
        ItemStack main = p.getMainHandItem().copy();
        p.getInventory().clearOrCountMatchingItems(s -> s.is(EvilGod.KAI.get()) || s.is(EvilGod.SCYTHE.get()) || Twin.isEcho(s), -1, p.inventoryMenu.getCraftSlots());
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(EvilGod.KAI.get()));
        for (ItemStack s : new ItemStack[]{main})
            if (!s.isEmpty() && !s.is(EvilGod.KAI.get()) && !s.is(EvilGod.SCYTHE.get()) && !Twin.isEcho(s)) p.getInventory().placeItemBackInInventory(s);
        if (form(p) < 1) setForm(p, 1);
        int inf = MobEffectInstance.INFINITE_DURATION;
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, inf, 2, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, inf, 1, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, inf, 2, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, inf, 0, false, false));
        fx(p, CLAIM, 0);
        sound(p, SoundEvents.TOTEM_USE, 1F, 0.6F);
    }

    /** Removes a target completely; runs next tick so it is not done inside the damage event. */
    public static void eraseLater(Entity target, ServerPlayer by) {
        later(1, () -> {
            Entity e = target instanceof PartEntity<?> part ? part.getParent() : target;
            if (e.isRemoved()) return;
            if (e instanceof Player other) {
                if (!isDemon(other)) other.hurt(other.damageSources().genericKill(), Float.MAX_VALUE);
            } else remove(e);
        });
    }

    private static void remove(Entity e) {
        if (e instanceof EnderDragon) e.kill(); else e.discard();
    }

    /** Spreads the destruction one ring per tick so the server does not freeze. */
    private static final class Erase {
        final ServerLevel level; final BlockPos c; final UUID owner; final int radius; final boolean blocks;
        int ring = 0;

        Erase(ServerLevel level, BlockPos c, UUID owner, int radius, boolean blocks) {
            this.level = level; this.c = c; this.owner = owner; this.radius = radius; this.blocks = blocks;
        }

        boolean tick() {
            if (blocks) blocks(ring);
            entities(ring);
            return ++ring > radius;
        }

        private void blocks(int r) {
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            int minY = Math.max(level.getMinBuildHeight(), c.getY() - radius / 2);
            int maxY = Math.min(level.getMaxBuildHeight() - 1, c.getY() + radius);
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                if ((int) Math.sqrt(x * x + z * z) != r) continue;
                for (int y = minY; y <= maxY; y++) {
                    if (r <= 2 && y < c.getY()) continue; // keep a pillar under the caster
                    m.set(c.getX() + x, y, c.getZ() + z);
                    if (!level.isLoaded(m)) continue;
                    BlockState s = level.getBlockState(m);
                    if (s.isAir() || s.getDestroySpeed(level, m) < 0) continue; // bedrock stays
                    if (level.getBlockEntity(m) instanceof Clearable box) box.clearContent();
                    level.setBlock(m, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
                }
            }
        }

        private void entities(int r) {
            for (Entity found : level.getEntities((Entity) null, new AABB(c).inflate(radius + 1), x -> true)) {
                Entity e = found instanceof PartEntity<?> part ? part.getParent() : found;
                double dx = e.getX() - c.getX() - 0.5, dz = e.getZ() - c.getZ() - 0.5;
                if (e.isRemoved() || dx * dx + dz * dz > (r + 1.0) * (r + 1.0)) continue;
                if (e instanceof Player pl) {
                    if (!pl.getUUID().equals(owner) && !isDemon(pl)) pl.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
                } else remove(e);
            }
        }
    }
}
