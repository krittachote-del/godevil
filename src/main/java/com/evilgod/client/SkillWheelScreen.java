package com.evilgod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import com.evilgod.Net;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

public class SkillWheelScreen extends Screen {
    private static final String[] NUMERALS = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};
    private final int count = slots();
    private int selected = Math.floorMod(Math.max(ClientState.armed, 0), count);
    private float turn = selected;

    private static int slots() {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        ClientState.Look look = player == null ? null : ClientState.LOOKS.get(player.getId());
        return look != null && look.form >= 3 ? 9 : 4;
    }

    public SkillWheelScreen() { super(Component.translatable("screen.evilgod.wheel")); }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("screen.evilgod.revert"), b -> revert())
                .bounds(6, 6, 120, 20).build());
    }

    private void revert() {
        Net.CH.sendToServer(new Net.Action(-2));
        onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private float ringRadius() { return Math.min(width, height) * (count > 7 ? 0.36F : 0.30F); }

    private float[] node(int i) {
        float a = (i - turn) * Mth.TWO_PI / count - Mth.HALF_PI;
        return new float[]{width / 2F + Mth.cos(a) * ringRadius(), height / 2F + Mth.sin(a) * ringRadius()};
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        float d = selected - turn;
        d -= count * Math.round(d / count);
        turn += d * 0.2F;
        float cx = width / 2F, cy = height / 2F, r = ringRadius();
        g.fill(0, 0, width, height, 0x90100004);

        int size = (int) (r * 2.9F);
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees((ClientState.ticks + partial) * 0.8F));
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, 0.45F);
        g.blit(WorldFx.OUTER, -size / 2, -size / 2, 0F, 0F, size, size, size, size);
        g.setColor(1, 1, 1, 1);
        g.pose().popPose();

        ring(g, cx, cy, r - 14, r + 14, 0xB0200208);
        ring(g, cx, cy, r + 14, r + 16, 0xFFD01830);
        ring(g, cx, cy, r - 16, r - 14, 0xFFD01830);
        for (int i = 0; i < count; i++) {
            float[] n = node(i);
            boolean on = i == selected;
            float rad = count > 7 ? (on ? 21 : 16) : on ? 26 : 19;
            ring(g, n[0], n[1], 0, rad, on ? 0xFF8A0A1C : 0xF0180A10);
            ring(g, n[0], n[1], rad, rad + 2, on ? 0xFFFF5060 : 0xFF701020);
            g.drawCenteredString(font, Component.literal(NUMERALS[i]), (int) n[0], (int) n[1] - 4, 0xFFFFE0E0);
        }
        g.drawCenteredString(font, Component.translatable(ClientState.skillKey(selected)), (int) cx, (int) cy - 10, 0xFFFF4050);
        g.drawCenteredString(font, Component.translatable(ClientState.skillKey(selected) + ".desc"), (int) cx, (int) cy + 4, 0xFFD0B0B0);
        g.drawCenteredString(font, Component.translatable("screen.evilgod.hint"), (int) cx, height - 22, 0xFFA08080);
        super.render(g, mx, my, partial);
    }

    private static void ring(GuiGraphics g, float x, float y, float inner, float outer, int color) {
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= 64; i++) {
            float a = i * Mth.TWO_PI / 64, c = Mth.cos(a), s = Mth.sin(a);
            b.vertex(m, x + c * outer, y + s * outer, 0).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).endVertex();
            b.vertex(m, x + c * inner, y + s * inner, 0).color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).endVertex();
        }
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
    }

    private void turnBy(int step) {
        selected = Math.floorMod(selected + step, count);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.6F));
    }

    private void choose(int i) {
        ClientState.armed = i;
        onClose();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (delta != 0) turnBy(delta > 0 ? -1 : 1);
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        for (int i = 0; i < count; i++) {
            float[] n = node(i);
            if (Math.hypot(mx - n[0], my - n[1]) <= 28) { choose(i); return true; }
        }
        if (Math.hypot(mx - width / 2.0, my - height / 2.0) < ringRadius()) choose(selected);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_LEFT) turnBy(-1);
        else if (key == GLFW.GLFW_KEY_RIGHT) turnBy(1);
        else if (key == GLFW.GLFW_KEY_ENTER) choose(selected);
        else if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + count) choose(key - GLFW.GLFW_KEY_1);
        else if (ClientEvents.WHEEL.matches(key, scan)) onClose();
        else if (ClientEvents.REVERT.matches(key, scan)) revert();
        else return super.keyPressed(key, scan, mods);
        return true;
    }
}
