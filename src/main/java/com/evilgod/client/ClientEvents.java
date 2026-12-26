package com.evilgod.client;

import com.evilgod.Arts;
import com.evilgod.Realm;
import com.evilgod.TheEnd;
import com.evilgod.Death;
import com.evilgod.Dominion;
import com.evilgod.EvilGod;
import com.evilgod.Glitch;
import com.evilgod.SogetsuItem;
import com.evilgod.Net;
import com.evilgod.Skills;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.Input;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = EvilGod.ID, value = Dist.CLIENT)
public class ClientEvents {
    public static final KeyMapping WHEEL = new KeyMapping("key.evilgod.wheel", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V, "key.categories.evilgod");

    public static final KeyMapping MORPH = key("morph", GLFW.GLFW_KEY_J);
    public static final KeyMapping RIFT = key("rift", GLFW.GLFW_KEY_U);
    public static final KeyMapping BANISH = key("banish", GLFW.GLFW_KEY_I);
    public static final KeyMapping REVERT = key("revert", GLFW.GLFW_KEY_N);
    public static final KeyMapping[] ARTS = {key("art0", GLFW.GLFW_KEY_Z), key("art1", GLFW.GLFW_KEY_X),
            key("art2", GLFW.GLFW_KEY_C), key("art3", GLFW.GLFW_KEY_B), key("art4", GLFW.GLFW_KEY_H)};

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.evilgod." + name, InputConstants.Type.KEYSYM, code, "key.categories.evilgod");
    }

    private static boolean holdingSword() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getMainHandItem().getItem() instanceof SogetsuItem;
    }

    private static boolean holdingScythe() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getMainHandItem().is(EvilGod.SCYTHE.get());
    }

    @Mod.EventBusSubscriber(modid = EvilGod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ModBus {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(WHEEL);
            e.register(REVERT);
            e.register(RIFT);
            e.register(BANISH);
            e.register(MORPH);
            for (KeyMapping k : ARTS) e.register(k);
        }
    }

    private static ClientState.Look myLook() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? null : ClientState.LOOKS.get(mc.player.getId());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) return;
        ClientState.tick();
        if (Cutscene.active() && (Cutscene.scene().type == Arts.EXCALIBUR || Cutscene.scene().type >= Death.DEATH) && mc.player != null) { // face the slash
            float yaw = Cutscene.scene().yaw;
            mc.player.setYRot(yaw);
            mc.player.setXRot(0);
            mc.player.yBodyRot = mc.player.yHeadRot = yaw;
        }
        while (MORPH.consumeClick())
            if (!Cutscene.active() && holdingSword()) Net.CH.sendToServer(new Net.Action(-3));
        while (RIFT.consumeClick())
            if (!Cutscene.active()) Net.CH.sendToServer(new Net.Action(7));
        while (BANISH.consumeClick())
            if (!Cutscene.active()) Net.CH.sendToServer(new Net.Action(8));
        while (REVERT.consumeClick())
            if (!Cutscene.active()) Net.CH.sendToServer(new Net.Action(-2));
        for (int i = 0; i < ARTS.length; i++)
            while (ARTS[i].consumeClick())
                if (!Cutscene.active() && holdingSword() && ClientState.ticks >= ClientState.artReady[i]) {
                    ClientState.artReady[i] = ClientState.ticks + (i == 4 && holdingScythe() ? 20 : Arts.COOLDOWN[i]);
                    Net.CH.sendToServer(new Net.Action(10 + i));
                }
        while (WHEEL.consumeClick()) {
            ClientState.Look l = myLook();
            if (Cutscene.active()) continue;
            if (l != null && l.demon) mc.setScreen(new SkillWheelScreen());
            else if (mc.player != null) mc.player.displayClientMessage(Component.translatable("msg.evilgod.need"), true);
        }
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (e.phase == TickEvent.Phase.START) Cutscene.frame(e.renderTickTime);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || e.getAction() != GLFW.GLFW_PRESS) return;
        if (Cutscene.active()) { e.setCanceled(true); return; }
        if (!mc.options.keyUse.matchesMouse(e.getButton())) return;
        if (ClientState.claimReady()) {
            Net.CH.sendToServer(new Net.Action(-1));
            e.setCanceled(true);
        } else if (ClientState.armed >= 0) {
            Net.CH.sendToServer(new Net.Action(ClientState.armed));
            ClientState.armed = -1; // right click goes back to Epic Fight guard afterwards
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent e) {
        if (!Cutscene.active()) return;
        Input in = e.getInput();
        in.leftImpulse = 0;
        in.forwardImpulse = 0;
        in.up = in.down = in.left = in.right = in.jumping = in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) { if (Cutscene.active()) e.setCanceled(true); }

    @SubscribeEvent
    public static void level(RenderLevelStageEvent e) {
        if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY)
            WorldFx.sky(e.getPoseStack(), e.getPartialTick());
        else if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES)
            WorldFx.world(e.getPoseStack(), e.getCamera().getPosition(), e.getPartialTick());
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor e) {
        float k = WorldFx.redness((float) e.getPartialTick());
        if (k <= 0) return;
        e.setRed(Mth.lerp(k, e.getRed(), 0.35F));
        e.setGreen(Mth.lerp(k, e.getGreen(), 0.01F));
        e.setBlue(Mth.lerp(k, e.getBlue(), 0.03F));
    }

    @SubscribeEvent
    public static void overlay(RenderGuiOverlayEvent.Pre e) {
        if (Cutscene.active()) { e.setCanceled(true); return; }
        ClientState.Look l = myLook();
        if (l == null || !l.demon || l.form < 2) return;
        if (e.getOverlay().id().equals(VanillaGuiOverlay.ARMOR_LEVEL.id())) e.setCanceled(true);
        if (!e.getOverlay().id().equals(VanillaGuiOverlay.PLAYER_HEALTH.id())) return;
        e.setCanceled(true);
        GuiGraphics g = e.getGuiGraphics();
        int x = e.getWindow().getGuiScaledWidth() / 2 - 91, y = e.getWindow().getGuiScaledHeight() - 39;
        int pulse = 150 + (int) (100 * Math.abs(Math.sin(ClientState.ticks * 0.1)));
        if (l.form >= 3) {
            var font = Minecraft.getInstance().font;
            g.pose().pushPose();
            g.pose().translate(x, y - 6, 0);
            g.pose().scale(2, 2, 1);
            g.drawString(font, "\u03A9", 0, 0, 0xFF000000 | pulse << 16 | 0x1020);
            g.pose().popPose();
            infinity(g, x + 34, y + 2, 17, 0xFF000000 | pulse << 16 | 0x2030);
            g.drawString(font, "ABSOLUTE", x + 55, y - 2, 0xFFFFC0C0);
        } else {
            infinity(g, x + 18, y + 4, 17, 0xFF000000 | pulse << 16 | 0x2030);
        }
    }

    private static void infinity(GuiGraphics g, int cx, int cy, int a, int color) {
        for (int i = 0; i < 160; i++) {
            double t = i * Math.PI * 2 / 160, q = 1 + Math.sin(t) * Math.sin(t);
            int x = cx + (int) Math.round(a * Math.cos(t) / q);
            int y = cy + (int) Math.round(a * 1.25 * Math.sin(t) * Math.cos(t) / q);
            g.fill(x - 1, y - 1, x + 1, y + 1, color);
        }
    }

    @SubscribeEvent
    public static void gui(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = e.getGuiGraphics();
        int w = e.getWindow().getGuiScaledWidth(), h = e.getWindow().getGuiScaledHeight();
        if (Cutscene.active()) {
            float t = Cutscene.scene().age(e.getPartialTick());
            if (Cutscene.scene().type == Death.DEATH && t < 60) // the world goes dark before the cut
                g.fill(0, 0, w, h, (int) (110 * Mth.clamp(t / 25, 0, 1)) << 24);
            int bar = (int) (h * 0.11F * Mth.clamp(Math.min(t / 12, (Cutscene.length() - t) / 12), 0, 1));
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
            int type = Cutscene.scene().type;
            int title = type <= Skills.FULL ? type : type - 5;
            if (type == Dominion.OVERWRITE) glitchBars(g, w, h, t);
            if (type == TheEnd.END) errorScreen(g, w, h, t);
            if (t > 8)
                g.drawCenteredString(mc.font, Component.translatable("skill.evilgod." + title), w / 2, h - bar / 2 - 4, 0xFFFF3040);
            // red flash at the moment of transformation
            float hit = type == Skills.FULL ? 90 : type == Skills.HALF ? 30 : type == Skills.LUCIFER ? 160
                    : type == Dominion.OVERWRITE ? 48 : type == Dominion.ABYSS ? 82 : type == Dominion.TIMESTOP ? 4 : type == Arts.EXCALIBUR ? 50 : type == Death.DEATH ? 60
                    : type == Death.MORPH ? 32 : type == TheEnd.END ? 50 : -100;
            if (t >= hit && t < hit + 12) g.fill(0, 0, w, h, (int) (170 * (1 - (t - hit) / 12)) << 24 | 0xFF2030);
        } else if (mc.screen == null) {
            if (holdingSword() && !mc.options.hideGui)
                for (int i = 0; i < ARTS.length; i++) {
                    int wait = ClientState.artReady[i] - ClientState.ticks;
                    Component line = Component.literal("[").append(ARTS[i].getTranslatedKeyMessage()).append("] ")
                            .append(Component.translatable("art.evilgod." + (!holdingScythe() ? i : i == 4 ? 5 : i == 0 ? 6 : i)))
                            .append(wait > 0 ? " " + (wait / 20 + 1) : "");
                    g.drawString(mc.font, line, w - mc.font.width(line) - 5, h - 72 + i * 10, wait > 0 ? 0xFF777070 : 0xFFFF5060);
                }
            if (ClientState.claimReady())
                g.drawCenteredString(mc.font, Component.translatable("msg.evilgod.claim"), w / 2, h / 2 + 24, 0xFFFF4050);
            else if (ClientState.armed >= 0)
                g.drawCenteredString(mc.font, Component.translatable("msg.evilgod.armed",
                        Component.translatable(ClientState.skillKey(ClientState.armed))), w / 2, h - 58, 0xFFFF6070);
        }
    }

    private static void glitchBars(GuiGraphics g, int w, int h, float t) {
        RandomSource r = RandomSource.create((long) (t / 2));
        for (int i = 0; i < 9; i++) {
            int y = r.nextInt(h), x = r.nextInt(w), length = 30 + r.nextInt(w / 2);
            g.fill(x, y, x + length, y + 1 + r.nextInt(4), i % 3 == 0 ? 0x90FFFFFF : 0x90E0102A);
        }
        g.drawCenteredString(Minecraft.getInstance().font, Glitch.text("OVERWRITE THE END", 7), w / 2, h / 4, 0xFFFFFFFF);
    }

    private static void errorScreen(GuiGraphics g, int w, int h, float t) {
        var font = Minecraft.getInstance().font;
        RandomSource r = RandomSource.create((long) (t / 2) * 7);
        for (int i = 0; i < (t > 48 ? 24 : 8); i++) {
            int y = r.nextInt(h), x = r.nextInt(w);
            g.fill(x, y, x + 20 + r.nextInt(w / 2), y + 1 + r.nextInt(5),
                    i % 3 == 0 ? 0x80FFFFFF : i % 3 == 1 ? 0xA0E0102A : 0xC0000000);
        }
        String[] log = {"[FATAL] evilgod.TheEndException: world.exists == false", "    at reality.Entity.live(Entity.java:0)",
                "    at scythe.TheEnd.now(TheEnd.java:999999)", "ERROR 0xDEAD: every being has reached THE END",
                "> recovery failed. no survivors found."};
        for (int i = 0; i < log.length && t > 8 + i * 8; i++)
            g.drawString(font, Glitch.text(log[i], i), 8, h / 8 + 6 + i * 11, 0xFFFFFFFF);
        if (t >= 48) {
            g.pose().pushPose();
            g.pose().translate(w / 2F + r.nextInt(5) - 2, h / 2F + r.nextInt(5) - 2, 0);
            g.pose().scale(5, 5, 1);
            g.drawCenteredString(font, Glitch.text("THE END", 13), 0, -4, 0xFFFFFFFF);
            g.pose().popPose();
        }
    }

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles e) {
        float k = ClientState.shake;
        if (k < 0.05F) return;
        e.setPitch(e.getPitch() + (float) (Math.random() - 0.5) * 5 * k);
        e.setRoll(e.getRoll() + (float) (Math.random() - 0.5) * 7 * k);
    }

    /** Replaces every vanilla and Epic Fight stat line on Sogetsu. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tooltip(ItemTooltipEvent e) {
        if (!(e.getItemStack().getItem() instanceof SogetsuItem)) return;
        var tip = e.getToolTip();
        while (tip.size() > 1) tip.remove(tip.size() - 1);
        tip.add(Component.empty());
        for (int i = 1; i <= 4; i++)
            tip.add(Component.translatable("lore.evilgod." + i)
                    .withStyle(i == 4 ? ChatFormatting.DARK_RED : ChatFormatting.RED, ChatFormatting.ITALIC));
        tip.add(Component.empty());
        tip.add(Component.literal("Attack Damage: ").withStyle(ChatFormatting.DARK_RED).append(Glitch.text("Evil God", 2)));
        tip.add(Component.literal("Attack Speed: ").withStyle(ChatFormatting.DARK_RED).append(Glitch.text("Evil God", 3)));
        tip.add(Component.empty());
        for (int i = 0; i < ARTS.length; i++)
            tip.add(Component.literal("[").append(ARTS[i].getTranslatedKeyMessage()).append("] ")
                    .append(Component.translatable("art.evilgod." + (!e.getItemStack().is(EvilGod.SCYTHE.get()) ? i : i == 4 ? 5 : i == 0 ? 6 : i)))
                    .withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("[").append(MORPH.getTranslatedKeyMessage()).append("] ")
                .append(Component.translatable("key.evilgod.morph")).withStyle(ChatFormatting.DARK_RED));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { ClientState.reset(); }
}
