package com.evilgod;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** Sword to scythe switching, and the scythe's Death skill. */
@Mod.EventBusSubscriber(modid = EvilGod.ID)
public class Death {
    public static final int DEATH = 13, MORPH = 14; // effect ids
    private static final Set<UUID> DOOMED = new HashSet<>();

    public static boolean doomed(Entity e) { return DOOMED.contains(e.getUUID()); }

    public static void morph(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive() || Skills.isBusy(p)) return;
        ItemStack main = p.getMainHandItem();
        if (main.is(EvilGod.KAI.get())) {
            Skills.busy(p, 50);
            send(p, MORPH, p.position(), 0);
            sound(p, SoundEvents.END_PORTAL_SPAWN, 1.5F, 1.5F);
            Skills.later(32, () -> {
                swap(p, EvilGod.KAI.get(), EvilGod.SCYTHE.get());
                sound(p, SoundEvents.TRIDENT_THUNDER, 2F, 0.7F);
            });
        } else if (main.is(EvilGod.SCYTHE.get())) {
            swap(p, EvilGod.SCYTHE.get(), EvilGod.KAI.get());
            send(p, MORPH, p.position(), 1);
            sound(p, SoundEvents.BEACON_ACTIVATE, 1.5F, 1.6F);
        }
    }

    private static void swap(ServerPlayer p, Item from, Item to) {
        ItemStack old = p.getMainHandItem();
        if (p.isRemoved() || !old.is(from)) return;
        ItemStack next = new ItemStack(to);
        if (old.getTag() != null) next.setTag(old.getTag().copy()); // keeps enchantments
        p.setItemInHand(InteractionHand.MAIN_HAND, next);
    }

    public static boolean cast(ServerPlayer p) {
        if (!Skills.isDemon(p)) {
            p.displayClientMessage(Component.translatable("msg.evilgod.need"), true);
            return false;
        }
        if (Skills.isBusy(p)) return false;
        Entity target = Dominion.aim(p, 64);
        if (target == null) {
            p.displayClientMessage(Component.translatable("msg.evilgod.notarget"), true);
            return false;
        }
        Dominion.hold(target, 62);
        Skills.busy(p, 100);
        send(p, DEATH, target.position(), (int) (target.getBbHeight() * 10));
        sound(p, SoundEvents.WITHER_SPAWN, 2F, 0.5F);
        Skills.later(40, () -> sound(p, SoundEvents.ENDER_DRAGON_GROWL, 2F, 0.4F));
        Skills.later(60, () -> reap(p, target));
        return true;
    }

    /** Skips health, armor, totems and cancelled death events; removes whatever is still there. */
    private static void reap(ServerPlayer p, Entity target) {
        Dominion.release(target);
        sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 3F, 0.4F);
        if (target.isRemoved()) return;
        DOOMED.add(target.getUUID());
        if (target instanceof LivingEntity living) {
            DamageSource source = p.damageSources().playerAttack(p);
            living.invulnerableTime = 0;
            living.getCombatTracker().recordDamage(source, living.getMaxHealth());
            living.setHealth(0);
            if (living instanceof EnderDragon dragon) dragon.kill();
            else living.die(source);
        }
        if (target instanceof Player player) {
            Skills.later(2, () -> player.setHealth(0));
            return;
        }
        Skills.later(30, () -> { // stuck at 0 HP or refusing to die: take it out of the world
            if (!target.isRemoved()) target.setRemoved(Entity.RemovalReason.KILLED);
            DOOMED.remove(target.getUUID());
        });
    }

    private static void send(ServerPlayer p, int type, Vec3 at, int extra) {
        Net.toTracking(p, new Net.Fx(type, p.getId(), at.x, at.y, at.z, p.getYRot(), extra));
    }

    private static void sound(ServerPlayer p, SoundEvent s, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, pitch);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void death(LivingDeathEvent e) {
        if (doomed(e.getEntity())) e.setCanceled(false);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) { DOOMED.remove(e.getEntity().getUUID()); }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) { DOOMED.clear(); }
}
