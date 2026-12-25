package com.evilgod;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** The three extra skills of the full demon god. */
@Mod.EventBusSubscriber(modid = EvilGod.ID)
public class Dominion {
    public static final int OVERWRITE = 9, TIMESTOP = 10, ABYSS = 11; // effect ids
    private static final int[] COOLDOWN = {100, 500, 240};
    private static final Map<UUID, long[]> READY = new HashMap<>();
    private static final Map<Entity, Hold> HELD = new HashMap<>();
    private static final List<Stop> STOPS = new ArrayList<>();
    private static final List<Pit> PITS = new ArrayList<>();

    private record Hold(Vec3 pos, long until) {}
    private record Stop(ServerLevel level, Vec3 center, ServerPlayer owner, long until) {}
    private static final class Pit {
        final ServerLevel level; final Vec3 center; final ServerPlayer owner; int age;
        Pit(ServerLevel level, Vec3 center, ServerPlayer owner) { this.level = level; this.center = center; this.owner = owner; }
    }

    public static void use(ServerPlayer p, int index) {
        if (Skills.form(p) < 3 || index < 0 || index > 2) return;
        long now = p.level().getGameTime();
        long[] ready = READY.computeIfAbsent(p.getUUID(), k -> new long[3]);
        if (ready[index] > now) {
            p.displayClientMessage(Component.translatable("msg.evilgod.cooldown", (ready[index] - now) / 20 + 1), true);
            return;
        }
        boolean done = switch (index) {
            case 0 -> overwrite(p);
            case 1 -> timeStop(p);
            default -> abyss(p);
        };
        if (done) ready[index] = now + COOLDOWN[index];
    }

    private static boolean victim(Entity e, ServerPlayer owner) {
        if (!(e instanceof LivingEntity) || e instanceof ArmorStand || e == owner || e.isSpectator()) return false;
        if (e instanceof Player other && Skills.isDemon(other)) return false;
        return !(e instanceof TamableAnimal pet && pet.isOwnedBy(owner));
    }

    private static Vec3 lookPoint(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        return p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
    }

    static Entity aim(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), end = lookPoint(p, range);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, new AABB(eye, end).inflate(1),
                e -> (e instanceof LivingEntity || e instanceof PartEntity<?>) && !e.isSpectator(), 0.5F);
        if (hit == null) return null;
        Entity e = hit.getEntity();
        return e instanceof PartEntity<?> part ? part.getParent() : e;
    }

    private static void send(ServerPlayer p, int type, Vec3 at, int extra) {
        Net.toTracking(p, new Net.Fx(type, p.getId(), at.x, at.y, at.z, p.getYRot(), extra));
    }

    private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
    }

    private static void slow(Player other, int ticks) {
        other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 9));
        other.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, ticks, 4));
        other.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 9));
    }

    static void release(Entity e) { HELD.remove(e); }

    static void hold(Entity e, int ticks) {
        if (e instanceof Player other) slow(other, ticks);
        else HELD.put(e, new Hold(e.position(), e.level().getGameTime() + ticks));
    }

    // ---- Overwrite the End: one target stops having ever existed ----
    private static boolean overwrite(ServerPlayer p) {
        Entity target = aim(p, 64);
        if (target == null) {
            p.displayClientMessage(Component.translatable("msg.evilgod.notarget"), true);
            return false;
        }
        if (target instanceof ServerPlayer other && (Skills.isDemon(other) || !p.hasPermissions(2)
                || p.server.isSingleplayerOwner(other.getGameProfile()))) {
            p.displayClientMessage(Component.translatable("msg.evilgod.protected"), true);
            return false;
        }
        hold(target, 60);
        Skills.busy(p, 70);
        send(p, OVERWRITE, target.position(), (int) (target.getBbHeight() * 10));
        sound(p, SoundEvents.END_PORTAL_SPAWN, 2F, 1.8F);
        Skills.later(48, () -> {
            HELD.remove(target);
            if (target.isRemoved()) return;
            Component name = target.getDisplayName();
            if (target instanceof ServerPlayer other) Erased.erase(other);
            else if (target instanceof EnderDragon) target.kill();
            else target.discard();
            sound(p, SoundEvents.WARDEN_SONIC_BOOM, 2F, 1.4F);
            p.server.getPlayerList().broadcastSystemMessage(Component.translatable("msg.evilgod.overwritten", name), false);
        });
        return true;
    }

    // ---- Abyssal Time Stop: everything around freezes for 10 seconds ----
    private static boolean timeStop(ServerPlayer p) {
        Stop stop = new Stop(p.serverLevel(), p.position(), p, p.level().getGameTime() + 200);
        STOPS.add(stop);
        freeze(stop);
        for (Player other : stop.level.players())
            if (other != p && !Skills.isDemon(other) && other.distanceTo(p) < 40) slow(other, 200);
        Skills.busy(p, 45);
        send(p, TIMESTOP, p.position(), 0);
        sound(p, SoundEvents.BEACON_DEACTIVATE, 3F, 0.5F);
        return true;
    }

    private static void freeze(Stop s) {
        long left = s.until - s.level.getGameTime();
        for (Entity e : s.level.getEntities((Entity) null, new AABB(s.center, s.center).inflate(40), x -> true)) {
            if (HELD.containsKey(e) || e instanceof Player || e instanceof PartEntity<?> || e instanceof HangingEntity) continue;
            if (e instanceof TamableAnimal pet && pet.isOwnedBy(s.owner)) continue;
            hold(e, (int) left);
        }
    }

    // ---- Blood Abyss: a black core drags everything in and erases it ----
    private static boolean abyss(ServerPlayer p) {
        Entity target = aim(p, 48);
        Vec3 center = (target != null ? target.position() : lookPoint(p, 48)).add(0, 4, 0);
        PITS.add(new Pit(p.serverLevel(), center, p));
        Skills.busy(p, 90);
        send(p, ABYSS, center, 0);
        sound(p, SoundEvents.WITHER_SPAWN, 2F, 1.6F);
        return true;
    }

    private static boolean tickPit(Pit pit) {
        pit.age++;
        double range = pit.age < 82 ? 22 : 10;
        for (Entity e : pit.level.getEntities((Entity) null, new AABB(pit.center, pit.center).inflate(range),
                x -> victim(x, pit.owner))) {
            if (pit.age >= 82) {
                Skills.eraseLater(e, pit.owner);
                continue;
            }
            HELD.remove(e);
            Vec3 to = pit.center.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
            e.setDeltaMovement(to.length() < 0.6 ? Vec3.ZERO : to.normalize().scale(Math.min(0.9, to.length() * 0.2)));
            e.hurtMarked = true;
            e.fallDistance = 0;
        }
        if (pit.age < 82) return false;
        pit.level.playSound(null, pit.center.x, pit.center.y, pit.center.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 4F, 0.4F);
        return true;
    }

    @SubscribeEvent
    public static void livingTick(LivingEvent.LivingTickEvent e) {
        if (!e.getEntity().level().isClientSide && HELD.containsKey(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        STOPS.removeIf(s -> {
            if (s.level.getGameTime() >= s.until) return true;
            if (s.level.getGameTime() % 10 == 0) freeze(s);
            return false;
        });
        HELD.entrySet().removeIf(entry -> {
            Entity held = entry.getKey();
            if (held.isRemoved() || held.level().getGameTime() >= entry.getValue().until()) return true;
            held.setDeltaMovement(Vec3.ZERO);
            held.invulnerableTime = 0; // every hit counts while time is stopped
            if (!(held instanceof LivingEntity)) held.setPos(entry.getValue().pos());
            return false;
        });
        PITS.removeIf(Dominion::tickPit);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) { HELD.clear(); STOPS.clear(); PITS.clear(); READY.clear(); }
}
