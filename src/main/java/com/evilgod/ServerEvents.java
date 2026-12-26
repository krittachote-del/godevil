package com.evilgod;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = EvilGod.ID)
public class ServerEvents {
    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("evilgod").requires(s -> s.hasPermission(2))
                .executes(c -> { Skills.enable(c.getSource().getPlayerOrException()); return 1; })
                .then(Commands.literal("off")
                        .executes(c -> { Skills.disable(c.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("restore").then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                    String name = StringArgumentType.getString(c, "name");
                    boolean ok = Erased.restore(c.getSource().getServer(), name);
                    c.getSource().sendSuccess(() -> Component.literal(ok ? "Restored " + name
                            : "Nothing restored for " + name + " (the player must be offline)"), true);
                    return ok ? 1 : 0;
                })))
                .then(Commands.literal("release").then(Commands.argument("who", StringArgumentType.word()).executes(c -> {
                    if (c.getSource().getEntity() != null && Realm.prisoner(c.getSource().getEntity())) return 0;
                    int n = Realm.release(c.getSource().getServer(), StringArgumentType.getString(c, "who"));
                    c.getSource().sendSuccess(() -> Component.literal("Released from the void: " + n), true);
                    return n;
                })))
                .then(Commands.literal("blocks").then(Commands.argument("destroy", BoolArgumentType.bool()).executes(c -> {
                    boolean on = BoolArgumentType.getBool(c, "destroy");
                    Skills.data(c.getSource().getPlayerOrException()).putBoolean("noBlocks", !on);
                    c.getSource().sendSuccess(() -> Component.literal("Destroy blocks: " + on), false);
                    return 1;
                })))
                .then(Commands.literal("radius").then(Commands.argument("blocks", IntegerArgumentType.integer(4, 96)).executes(c -> {
                    int r = IntegerArgumentType.getInteger(c, "blocks");
                    Skills.data(c.getSource().getPlayerOrException()).putInt("radius", r);
                    c.getSource().sendSuccess(() -> Component.literal("Radius: " + r), false);
                    return 1;
                }))));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Skills.immortal(p)) {
            e.setCanceled(true);
            return;
        }
        if (e.getSource().getEntity() instanceof ServerPlayer a && a != e.getEntity() && Skills.isDemon(a) && Skills.form(a) >= 2) {
            e.setCanceled(true);
            Skills.eraseLater(e.getEntity(), a);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Skills.immortal(p)) {
            e.setCanceled(true);
            p.setHealth(p.getMaxHealth());
        }
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !Skills.immortal(p)) return;
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.clearFire();
        p.setAirSupply(p.getMaxAirSupply());
        p.fallDistance = 0;
        if (Skills.form(p) >= 2 && !p.getAbilities().mayfly) {
            p.getAbilities().mayfly = true;
            p.onUpdateAbilities();
        }
        if (p.getY() < p.level().getMinBuildHeight() - 20) p.teleportTo(p.getX(), 100, p.getZ());
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) Skills.tick();
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) Skills.sync(p); }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (Skills.isDemon(p)) Skills.health(p);
        Skills.sync(p);
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) Skills.sync(p); }

    @SubscribeEvent
    public static void tracking(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof ServerPlayer t && e.getEntity() instanceof ServerPlayer viewer)
            Net.CH.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> viewer),
                    new Net.State(t.getId(), Skills.isDemon(t), Skills.form(t)));
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) { Skills.clear(); }
}
