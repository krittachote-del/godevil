package com.evilgod.client;

import com.evilgod.EvilGod;
import com.evilgod.Skills;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import static com.evilgod.client.Draw.*;

public class WorldFx {
    public static final ResourceLocation OUTER = tex("circle_outer"), INNER = tex("circle_inner"), EYE = tex("eye");

    private static ResourceLocation tex(String n) { return new ResourceLocation(EvilGod.ID, "textures/fx/" + n + ".png"); }

    private static float ramp(float t, float from, float to) {
        float k = Mth.clamp((t - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** 0..1 strength of the blood red sky. */
    public static float redness(float partial) {
        float best = 0;
        for (ClientState.Effect f : ClientState.FX) {
            float t = f.age(partial);
            if (f.type == Skills.LUCIFER) best = Math.max(best, ramp(t, 0, 40) * (1 - ramp(t, f.life - 40, f.life)));
            if (f.type == Skills.FULL) best = Math.max(best, .8F * ramp(t, 20, 60) * (1 - ramp(t, f.life - 30, f.life)));
        }
        return best;
    }

    public static void sky(PoseStack p, float partial) {
        float k = redness(partial);
        if (k <= 0) return;
        Draw.begin();
        int color = (int) (235 * k) << 24 | 0x4A0208;
        float r = 60;
        // dome drawn right after the sky so terrain still covers it
        for (int i = 0; i < 6; i++) for (int j = 0; j < 16; j++) {
            float a = -0.5F + i * (Mth.HALF_PI + 0.5F) / 6, b = -0.5F + (i + 1) * (Mth.HALF_PI + 0.5F) / 6;
            float c = j * Mth.TWO_PI / 16, d = (j + 1) * Mth.TWO_PI / 16;
            quad(p, false, color, dome(r, a, c), dome(r, a, d), dome(r, b, d), dome(r, b, c));
        }
        Draw.flush(false);
    }

    private static Vector3f dome(float r, float up, float around) {
        return at(Mth.cos(up) * Mth.cos(around) * r, Mth.sin(up) * r, Mth.cos(up) * Mth.sin(around) * r);
    }

    private static void ground(PoseStack p, ResourceLocation tex, float y, float radius, float degrees, float alpha) {
        float a = degrees * Mth.DEG_TO_RAD, c = Mth.cos(a) * radius, s = Mth.sin(a) * radius;
        sprite(p, tex, at(0, y, 0), at(c, 0, s), at(s, 0, -c), alpha);
    }

    private static void circle(PoseStack p, float y, float radius, float t, float alpha) {
        ground(p, OUTER, y, radius, t * 1.2F, alpha);
        ground(p, INNER, y + .02F, radius, -t * 2, alpha);
    }

    private static void bolts(PoseStack p, float t, int count, float radius, float height) {
        RandomSource r = RandomSource.create((long) (t / 3));
        for (int i = 0; i < count; i++) {
            float a = r.nextFloat() * Mth.TWO_PI, d = radius * (.4F + r.nextFloat() * .6F);
            Vector3f last = at(Mth.cos(a) * d, height, Mth.sin(a) * d);
            for (int k = 1; k <= 8; k++) {
                Vector3f next = at(Mth.cos(a) * d + r.nextFloat() - .5F, height * (1 - k / 8F), Mth.sin(a) * d + r.nextFloat() - .5F);
                beam(p, true, 0x90FF1830, last, next, .2F);
                beam(p, true, 0xFFFFC0C0, last, next, .05F);
                last = next;
            }
        }
    }

    private static void wall(PoseStack p, float radius, float height, int argb) {
        for (int i = 0; i < 48; i++) {
            float a = i * Mth.TWO_PI / 48, b = (i + 1) * Mth.TWO_PI / 48;
            float x0 = Mth.cos(a) * radius, z0 = Mth.sin(a) * radius, x1 = Mth.cos(b) * radius, z1 = Mth.sin(b) * radius;
            quad(p, true, argb, at(x0, 0, z0), at(x1, 0, z1), at(x1, height, z1), at(x0, height, z0));
        }
    }

    private static Vec3 forward(float yaw) {
        return new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0, Mth.cos(yaw * Mth.DEG_TO_RAD));
    }

    private static void move(PoseStack p, Vec3 to, Vec3 cam) {
        p.translate(to.x - cam.x, to.y - cam.y, to.z - cam.z);
    }

    public static void world(PoseStack p, Vec3 cam, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float time = ClientState.ticks + partial;
        MultiBufferSource.BufferSource items = mc.renderBuffers().bufferSource();
        Draw.begin();
        for (ClientState.Effect f : ClientState.FX) effect(p, cam, f, f.age(partial), items);
        for (Player pl : mc.level.players()) {
            ClientState.Look l = ClientState.LOOKS.get(pl.getId());
            if (l == null || !l.demon || l.form < 2 || pl.isInvisible() || pl.isSpectator()) continue;
            if (pl == mc.player && mc.options.getCameraType().isFirstPerson() && !Cutscene.active()) continue;
            p.pushPose();
            move(p, pl.getPosition(partial), cam);
            p.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, pl.yBodyRotO, pl.yBodyRot)));
            float right = ramp(time, l.rightSince, l.rightSince + 45);
            Models.wings(p, -1, right, time);
            Models.crown(p, time, (1 - ramp(time, l.rightSince, l.rightSince + 50)) * 3);
            if (l.form >= 3) {
                Models.wings(p, 1, ramp(time, l.leftSince, l.leftSince + 45), time);
                float a = time * .02F, s = 1.8F * ramp(time, l.leftSince, l.leftSince + 30);
                Vector3f c = at(0, 1.35F, -.75F);
                sprite(p, OUTER, c, at(Mth.cos(a) * s, Mth.sin(a) * s, 0), at(-Mth.sin(a) * s, Mth.cos(a) * s, 0), .9F);
                sprite(p, INNER, c, at(Mth.cos(-a * 1.7F) * s, Mth.sin(-a * 1.7F) * s, 0),
                        at(-Mth.sin(-a * 1.7F) * s, Mth.cos(-a * 1.7F) * s, 0), .9F);
            }
            p.popPose();
        }
        items.endBatch();
        Draw.flush(true);
    }

    private static void effect(PoseStack p, Vec3 cam, ClientState.Effect f, float t, MultiBufferSource items) {
        Vec3 ahead = forward(f.yaw);
        p.pushPose();
        switch (f.type) {
            case Skills.SUMMON -> {
                move(p, f.pos.add(ahead.scale(3)), cam);
                float open = ramp(t, 0, 30);
                circle(p, .06F, 3.6F * open, t, 1);
                ground(p, OUTER, .45F + .1F * Mth.sin(t * .1F), 2.2F * open, -t * 3, .5F);
                for (int i = 0; i < 20; i++) {
                    float a = i * Mth.TWO_PI / 20 + t * .03F, h = (1 + Mth.sin(t * .2F + i * 1.7F)) * ramp(t, 20, 50);
                    beam(p, true, 0x70FF1028, at(Mth.cos(a) * 3.2F, 0, Mth.sin(a) * 3.2F), at(Mth.cos(a) * 3.2F, h, Mth.sin(a) * 3.2F), .07F);
                }
                if (t > 40) {
                    float rise = ramp(t, 40, 95);
                    ItemStack sword = new ItemStack(EvilGod.SOGETSU.get());
                    for (int s = -1; s <= 1; s += 2) {
                        p.pushPose();
                        float side = s * .65F;
                        p.translate(-Mth.cos(f.yaw * Mth.DEG_TO_RAD) * side, -.8F + 2.2F * rise + .07F * Mth.sin(t * .1F + s),
                                -Mth.sin(f.yaw * Mth.DEG_TO_RAD) * side);
                        p.mulPose(Axis.YP.rotationDegrees(-f.yaw));
                        p.mulPose(Axis.ZP.rotationDegrees(s * 14));
                        p.scale(1.2F, 1.2F, 1.2F);
                        Minecraft.getInstance().getItemRenderer().renderStatic(sword, ItemDisplayContext.NONE, 0xF000F0,
                                OverlayTexture.NO_OVERLAY, p, items, Minecraft.getInstance().level, 0);
                        p.popPose();
                    }
                }
            }
            case Skills.CLAIM -> {
                move(p, f.pos, cam);
                float k = t / 40;
                circle(p, .08F, 1 + 5 * k, t, 1 - k);
                wall(p, .6F + 3 * k, 5, (int) (110 * (1 - k)) << 24 | 0xFF1028);
                bolts(p, t, 3, 2, 8);
            }
            case Skills.LUCIFER -> {
                float fade = 1 - ramp(t, f.life - 45, f.life);
                p.pushPose();
                move(p, f.pos.add(ahead.scale(10)), cam);
                circle(p, 34, 16 * ramp(t, 10, 60), t * .5F, fade);
                if (t > 40) {
                    float y = 4 + 38 * (1 - ramp(t, 40, 135)) + 45 * (1 - fade);
                    wall(p, 2.5F, 34, (int) (45 * fade) << 24 | 0xFF2038);
                    p.translate(0, y + .25F * Mth.sin(t * .05F), 0);
                    p.mulPose(Axis.YP.rotationDegrees(-f.yaw - 180));
                    p.scale(3.2F, 3.2F, 3.2F);
                    Models.lucifer(p, t, ramp(t, 95, 140), ramp(t, 145, 160) * fade);
                }
                p.popPose();
                move(p, f.pos, cam);
                float wave = t - 160;
                if (wave > 0 && wave <= f.extra + 1) {
                    wall(p, wave, 9, 0x80FF1830);
                    wall(p, Math.max(0, wave - 1.5F), 4, 0x70FFB0A0);
                    ground(p, OUTER, .2F, wave, t, .8F);
                }
                if (t > 60 && fade > .5F) bolts(p, t, t > 160 ? 9 : 3, Math.max(12, Math.min(wave, f.extra)), 30);
            }
            case Skills.HALF, Skills.FULL -> {
                boolean full = f.type == Skills.FULL;
                float fade = 1 - ramp(t, f.life - 25, f.life);
                move(p, f.pos, cam);
                circle(p, .05F, (full ? 5.5F : 3) * ramp(t, 0, 25), t, fade);
                if (t > 15 && t < (full ? 100 : 55)) bolts(p, t, full ? 6 : 3, full ? 7 : 3.5F, 14);
                float hit = full ? 90 : 30;
                if (t > hit - 8 && t < hit + 20) wall(p, .9F, 30, (int) (120 * (1 - Math.abs(t - hit) / 22)) << 24 | 0xFF1830);
                if (full) {
                    float open = ramp(t, 45, 80);
                    if (open > 0) {
                        float yaw = f.yaw * Mth.DEG_TO_RAD;
                        Vector3f right = at(-Mth.cos(yaw) * 14, 0, -Mth.sin(yaw) * 14);
                        sprite(p, EYE, at(-ahead.x * 35, 20, -ahead.z * 35), right, at(0, 7 * open, 0), fade);
                    }
                }
            }
            default -> {}
        }
        p.popPose();
    }
}
