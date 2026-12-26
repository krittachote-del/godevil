package com.evilgod;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;
import java.util.*;

/** The four Sogetsu sword arts. */
public class Arts {
    public static final int CRESCENT = 5, STORM = 6, DASH = 7, FALL = 8, EXCALIBUR = 12;
    public static final int[] COOLDOWN = {20, 80, 50, 120, 200};
    private static final Map<UUID, long[]> READY = new HashMap<>();

    public static void clear() { READY.clear(); }

    public static void use(ServerPlayer p, int art) {
        if (art < 0 || art > 4 || p.isSpectator() || !p.isAlive() || !(p.getMainHandItem().getItem() instanceof SogetsuItem) || Twin.isEcho(p.getMainHandItem())) return;
        long now = p.level().getGameTime();
        long[] ready = READY.computeIfAbsent(p.getUUID(), k -> new long[5]);
        if (ready[art] > now) return;
        ready[art] = now + COOLDOWN[art] - 2;
        p.swing(InteractionHand.MAIN_HAND, true);
        ServerLevel level = p.serverLevel();
        switch (art) {
            case 0 -> {
                if (p.getMainHandItem().is(EvilGod.SCYTHE.get())) { // the scythe's Z is THE END
                    ready[art] = TheEnd.cast(p) ? now + 400 : 0;
                    return;
                }
                Vec3 start = p.getEyePosition().add(0, -0.5, 0);
                Vec3 dir = p.getLookAngle();
                send(p, CRESCENT, start, (int) p.getXRot());
                sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 2F, 0.5F);
                Set<Entity> done = new HashSet<>();
                for (int t = 1; t <= 20; t++) {
                    int step = t;
                    Skills.later(t, () -> hit(p, level, done, start.add(dir.scale(step * 1.6)), 2.8, 30F));
                }
            }
            case 1 -> {
                send(p, STORM, p.position(), 0);
                sound(p, SoundEvents.TRIDENT_RIPTIDE_3, 2F, 0.6F);
                for (int t = 6; t <= 36; t += 6) {
                    int step = t;
                    Skills.later(t, () -> hit(p, level, new HashSet<>(), p.position().add(0, 1, 0), 2 + step * 0.17, 14F));
                }
            }
            case 2 -> {
                Vec3 start = p.position();
                float yaw = p.getYRot() * Mth.DEG_TO_RAD;
                Vec3 flat = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
                Vec3 end = start;
                for (double d = 0.5; d <= 12; d += 0.5) { // stop before walls
                    Vec3 next = start.add(flat.scale(d));
                    if (!level.noCollision(p, p.getBoundingBox().move(next.subtract(start)))) break;
                    end = next;
                }
                double length = start.distanceTo(end);
                send(p, DASH, start, (int) (length * 10));
                p.teleportTo(end.x, end.y, end.z);
                sound(p, SoundEvents.ENDER_DRAGON_FLAP, 2F, 1.6F);
                Skills.later(5, () -> {
                    Set<Entity> done = new HashSet<>();
                    for (double d = 0; d <= length + 1.5; d += 1.5)
                        hit(p, level, done, start.add(flat.scale(d)).add(0, 1, 0), 3, 45F);
                    sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 2F, 0.5F);
                });
            }
            case 4 -> {
                if (p.getMainHandItem().is(EvilGod.SCYTHE.get())) { // the scythe's finisher is Death
                    if (!Death.cast(p)) ready[art] = 0;
                    return;
                }
                Vec3 start = p.position();
                float yaw = p.getYRot() * Mth.DEG_TO_RAD;
                Vec3 flat = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
                Skills.busy(p, 70);
                send(p, EXCALIBUR, start, 0);
                sound(p, SoundEvents.BEACON_ACTIVATE, 3F, 0.6F);
                Skills.later(24, () -> sound(p, SoundEvents.BEACON_POWER_SELECT, 3F, 0.5F));
                Skills.later(50, () -> {
                    if (p.isRemoved() || p.level() != level) return;
                    Set<Entity> done = new HashSet<>();
                    for (double d = 1; d <= 48; d += 2) {
                        Vec3 c = start.add(flat.scale(d)).add(0, 1.5, 0);
                        for (Entity e : level.getEntities(p, new AABB(c, c).inflate(4),
                                x -> x instanceof LivingEntity || x instanceof PartEntity<?>)) {
                            Entity whole = e instanceof PartEntity<?> part ? part.getParent() : e;
                            if (!done.add(whole) || (whole instanceof TamableAnimal pet && pet.isOwnedBy(p))) continue;
                            e.hurt(p.damageSources().indirectMagic(p, p), 100F); // armor does not reduce it
                        }
                    }
                    sound(p, SoundEvents.GENERIC_EXPLODE, 4F, 0.5F);
                    sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 4F, 0.7F);
                });
            }
            default -> {
                Vec3 target = p.pick(32, 1.0F, false).getLocation();
                HitResult floor = level.clip(new ClipContext(target.add(0, 0.5, 0), target.add(0, -24, 0),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                Vec3 ground = floor.getType() == HitResult.Type.MISS ? target : floor.getLocation();
                send(p, FALL, ground, 0);
                sound(p, SoundEvents.END_PORTAL_SPAWN, 1F, 1.4F);
                Skills.later(22, () -> {
                    hit(p, level, new HashSet<>(), ground.add(0, 1, 0), 10, 60F);
                    level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 3F, 0.6F);
                });
            }
        }
    }

    private static void send(ServerPlayer p, int type, Vec3 at, int extra) {
        Net.toTracking(p, new Net.Fx(type, p.getId(), at.x, at.y, at.z, p.getYRot(), extra));
    }

    private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
    }

    private static void hit(ServerPlayer p, ServerLevel level, Set<Entity> done, Vec3 c, double r, float damage) {
        if (p.isRemoved() || p.level() != level) return;
        for (Entity e : level.getEntities(p, new AABB(c, c).inflate(r), x -> x instanceof LivingEntity || x instanceof PartEntity<?>)) {
            Entity whole = e instanceof PartEntity<?> part ? part.getParent() : e;
            if (whole == p || !done.add(whole) || (whole instanceof TamableAnimal pet && pet.isOwnedBy(p))) continue;
            e.hurt(p.damageSources().playerAttack(p), damage);
        }
    }
}
