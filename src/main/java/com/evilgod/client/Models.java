package com.evilgod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import static com.evilgod.client.Draw.*;

/** Code-built 3D models. Local space: +Z forward, -X the model's right hand side. */
public class Models {
    private static final float[] RAISE = {58, 30, 4, -22};
    private static final float[] SPAN = {2.3F, 2.6F, 2.2F, 1.7F};

    public static void wing(PoseStack p, int side, int index, float raise, float grow, float time, float scale) {
        if (grow <= 0) return;
        float flap = Mth.sin(time * 0.08F + index * 0.6F) * 6;
        float len = SPAN[index % 4];
        p.pushPose();
        p.translate(side * 0.12F, 1.35F - index * 0.07F, -0.2F - index * 0.035F);
        p.mulPose(Axis.YP.rotationDegrees(side * (24 + flap)));
        p.mulPose(Axis.ZP.rotationDegrees(side * (raise + flap * 0.6F)));
        p.scale(scale * grow, scale * grow, scale * grow);
        Vector3f root = at(0, 0, 0), elbow = at(side * len * .45F, len * .2F, 0), tip = at(side * len, len * .04F, 0);
        beam(p, false, 0xFF120A10, root, elbow, 0.12F);
        beam(p, false, 0xFF120A10, elbow, tip, 0.08F);
        beam(p, true, 0x90FF1830, new Vector3f(root).add(0, .06F, 0), new Vector3f(elbow).add(0, .06F, 0), 0.035F);
        beam(p, true, 0x90FF1830, new Vector3f(elbow).add(0, .06F, 0), new Vector3f(tip).add(0, .04F, 0), 0.025F);
        for (int k = 0; k < 11; k++) {
            float u = k / 10F;
            Vector3f base = u < .45F ? new Vector3f(root).lerp(elbow, u / .45F) : new Vector3f(elbow).lerp(tip, (u - .45F) / .55F);
            float angle = (-98 + 88 * u * u) * Mth.DEG_TO_RAD;
            float feather = len * (0.3F + 0.28F * Mth.sin(u * 2.5F) + (k % 2) * 0.05F);
            float dx = side * Mth.cos(angle), dy = Mth.sin(angle), z = -0.006F * k;
            Vector3f end = at(base.x + dx * feather, base.y + dy * feather, z);
            Vector3f mid = at(base.x + dx * feather * .55F, base.y + dy * feather * .55F, z);
            Vector3f l = new Vector3f(mid).add(-dy * .12F, dx * .12F, 0), r = new Vector3f(mid).add(dy * .12F, -dx * .12F, 0);
            quad(p, false, k % 2 == 0 ? 0xFF140A12 : 0xFF260813, at(base.x, base.y, z), l, end, r);
            beam(p, true, 0x60C00820, mid, end, 0.02F);
        }
        p.popPose();
    }

    public static void wings(PoseStack p, int side, float grow, float time) {
        for (int i = 0; i < 4; i++)
            wing(p, side, i, RAISE[i], Mth.clamp(grow * 2.2F - i * 0.35F, 0, 1), time, 1);
    }

    public static void crown(PoseStack p, float time, float drop) {
        p.pushPose();
        p.translate(0, 2.3F + Mth.sin(time * 0.07F) * 0.04F + drop, 0);
        p.mulPose(Axis.YP.rotationDegrees(time * 1.4F));
        int n = 12;
        for (int i = 0; i < n; i++) {
            float a = i * Mth.TWO_PI / n, b = (i + 1) * Mth.TWO_PI / n, m = (a + b) / 2;
            Vector3f a0 = at(Mth.cos(a) * .34F, 0, Mth.sin(a) * .34F), b0 = at(Mth.cos(b) * .34F, 0, Mth.sin(b) * .34F);
            Vector3f a1 = new Vector3f(a0).add(0, .09F, 0), b1 = new Vector3f(b0).add(0, .09F, 0);
            quad(p, false, 0xFF170D14, a0, b0, b1, a1);
            float h = i % 4 == 0 ? .46F : i % 2 == 0 ? .27F : .15F;
            Vector3f apex = at(Mth.cos(m) * .44F, .09F + h, Mth.sin(m) * .44F);
            quad(p, false, i % 2 == 0 ? 0xFF241019 : 0xFF3A0A16, a1, b1, apex, apex);
            beam(p, true, 0xC0FF1028, a0, b0, 0.025F);
            beam(p, true, 0x80FF2038, a1, apex, 0.014F);
            if (i % 4 == 0) box(p, true, 0xFFFF2038, a0.x - .025F, .02F, a0.z - .025F, a0.x + .025F, .08F, a0.z + .025F);
        }
        p.popPose();
    }

    public static void lucifer(PoseStack p, float time, float wingOpen, float armRaise) {
        int armor = 0xFF1B121A, plate = 0xFF2C1E2A, red = 0xFF7E0A18, skin = 0xFFD9C9C4, hair = 0xFFE9E6F0;
        for (int s = -1; s <= 1; s += 2) {
            box(p, false, armor, s * .12F - .08F, .1F, -.09F, s * .12F + .08F, .82F, .09F);
            box(p, false, red, s * .12F - .095F, 0, -.1F, s * .12F + .095F, .14F, .13F);
            box(p, false, plate, s * .12F - .09F, .42F, .06F, s * .12F + .09F, .56F, .12F);
            box(p, false, plate, s * .37F - .14F, 1.36F, -.17F, s * .37F + .14F, 1.54F, .17F);
            Vector3f spike = at(s * .66F, 1.82F, -.02F);
            quad(p, false, red, at(s * .36F, 1.54F, -.1F), at(s * .5F, 1.54F, 0), spike, at(s * .36F, 1.54F, .1F));
        }
        // coat tails
        float sway = Mth.sin(time * 0.06F) * 0.06F;
        for (int i = -2; i <= 2; i++) {
            float x = i * .11F;
            quad(p, false, i % 2 == 0 ? 0xFF160B12 : 0xFF2A0711, at(x - .06F, .84F, -.13F), at(x + .06F, .84F, -.13F),
                    at(x * 1.7F + .08F, .06F + Math.abs(i) * .09F, -.34F - sway), at(x * 1.7F - .08F, .06F + Math.abs(i) * .09F, -.34F - sway));
        }
        box(p, false, red, -.22F, .8F, -.14F, .22F, .9F, .14F);
        box(p, false, armor, -.25F, .9F, -.13F, .25F, 1.48F, .13F);
        box(p, false, plate, -.2F, 1.18F, .1F, .2F, 1.44F, .18F);
        box(p, true, 0xFFFF2030, -.045F, 1.24F, .17F, .045F, 1.34F, .2F);
        for (int s = -1; s <= 1; s += 2) {
            p.pushPose();
            p.translate(s * .34F, 1.42F, 0);
            float lift = s < 0 ? armRaise : 0;
            p.mulPose(Axis.XP.rotationDegrees(-150 * lift));
            p.mulPose(Axis.ZP.rotationDegrees(s * (10 + 8 * (1 - lift))));
            box(p, false, armor, -.07F, -.46F, -.08F, .07F, .02F, .08F);
            box(p, false, red, -.082F, -.6F, -.092F, .082F, -.42F, .092F);
            box(p, false, skin, -.055F, -.74F, -.055F, .055F, -.6F, .055F);
            if (lift > 0.5F) {
                float r = .13F + .03F * Mth.sin(time * .6F);
                box(p, true, 0xC0FF1830, -r, -1 - r, -r, r, -1 + r, r);
                box(p, true, 0xFFFFD0C0, -.06F, -1.06F, -.06F, .06F, -.94F, .06F);
            }
            p.popPose();
        }
        box(p, false, skin, -.06F, 1.48F, -.06F, .06F, 1.54F, .06F);
        box(p, false, skin, -.15F, 1.54F, -.13F, .15F, 1.86F, .14F);
        box(p, false, hair, -.18F, 1.82F, -.17F, .18F, 1.93F, .16F);
        box(p, false, hair, -.19F, 1.05F, -.2F, .19F, 1.86F, -.13F);
        for (int s = -1; s <= 1; s += 2) {
            box(p, false, hair, s * .17F - .035F, 1.3F, -.14F, s * .17F + .035F, 1.86F, .1F);
            box(p, true, 0xFFFF1020, s * .07F - .032F, 1.69F, .14F, s * .07F + .032F, 1.72F, .146F);
            Vector3f a = at(s * .14F, 1.88F, .04F), b = at(s * .33F, 2.02F, .06F), c = at(s * .36F, 2.22F, 0), d = at(s * .25F, 2.38F, -.06F);
            beam(p, false, 0xFF22101A, a, b, .09F);
            beam(p, false, 0xFF35101C, b, c, .065F);
            beam(p, false, 0xFF5A1020, c, d, .035F);
        }
        // broken halo
        for (int i = 0; i < 16; i++) {
            if (i % 5 == 2) continue;
            float a = i * Mth.TWO_PI / 16 + time * .02F, b = a + Mth.TWO_PI / 18;
            beam(p, true, 0xE0FF3848, at(Mth.cos(a) * .3F, 2.14F, Mth.sin(a) * .3F - .04F),
                    at(Mth.cos(b) * .3F, 2.14F, Mth.sin(b) * .3F - .04F), .04F);
        }
        float[] raise = {55, 15, -28};
        for (int s = -1; s <= 1; s += 2)
            for (int i = 0; i < 3; i++) wing(p, s, i, raise[i], wingOpen, time, 1.15F);
    }
}
