package com.evilgod.client;

import com.evilgod.Arts;
import com.evilgod.Realm;
import com.evilgod.TheEnd;
import com.evilgod.Death;
import com.evilgod.Dominion;
import com.evilgod.EvilGod;
import com.evilgod.Skills;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.Item;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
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
            if (f.type == Dominion.TIMESTOP) best = Math.max(best, .55F * ramp(t, 0, 8) * (1 - ramp(t, 185, 200)));
            if (f.type == Dominion.ABYSS) best = Math.max(best, .7F * ramp(t, 0, 30) * (1 - ramp(t, 90, 105)));
            if (f.type == Arts.EXCALIBUR) best = Math.max(best, .6F * ramp(t, 0, 30) * (1 - ramp(t, 66, 86)));
            if (f.type == Death.DEATH) best = Math.max(best, .95F * ramp(t, 0, 25) * (1 - ramp(t, 85, 110)));
            if (f.type == Death.MORPH && f.extra == 0) best = Math.max(best, .6F * ramp(t, 0, 12) * (1 - ramp(t, 38, 55)));
            if (f.type == TheEnd.END) best = Math.max(best, .98F * ramp(t, 0, 20) * (1 - ramp(t, 92, 115)));
            if (f.type == Realm.BANISH) best = Math.max(best, .6F * ramp(t, 0, 10) * (1 - ramp(t, 45, 62)));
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
        if (mc.level.dimension() == Realm.VOID) voidFloor(p, cam);
        for (ClientState.Effect f : ClientState.FX) effect(p, cam, f, f.age(partial), items);
        for (Player pl : mc.level.players()) {
            if (pl.getMainHandItem().getItem() instanceof com.evilgod.SogetsuItem && !pl.isInvisible() && !pl.isSpectator() && !Cutscene.active())
                aura(p, cam, pl, partial, time, pl != mc.player || !mc.options.getCameraType().isFirstPerson());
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

    private static int color(float alpha, int rgb) { return Mth.clamp((int) alpha, 0, 255) << 24 | rgb; }

    private static Player owner(ClientState.Effect f) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getEntity(f.caster) instanceof Player pl ? pl : null;
    }

    private static void sword(PoseStack p, MultiBufferSource items, Item item, float scale) {
        if (scale <= .01F) return;
        p.scale(scale, scale, scale);
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(new ItemStack(item), ItemDisplayContext.NONE, 0xF000F0,
                OverlayTexture.NO_OVERLAY, p, items, mc.level, 0);
    }

    /** Glowing crescent in the plane of the two axes, bulging toward "up". */
    private static void arc(PoseStack p, Vector3f right, Vector3f up, float radius, float sweep, float thick, int argb) {
        for (int i = 0; i < 20; i++) {
            float a = -sweep / 2 + sweep * i / 20, b = -sweep / 2 + sweep * (i + 1) / 20;
            float wa = thick * Mth.cos(a / sweep * Mth.PI), wb = thick * Mth.cos(b / sweep * Mth.PI);
            quad(p, true, argb, point(right, up, a, radius), point(right, up, b, radius),
                    point(right, up, b, radius - wb), point(right, up, a, radius - wa));
        }
    }

    private static Vector3f point(Vector3f right, Vector3f up, float angle, float radius) {
        return new Vector3f(up).mul(Mth.cos(angle) * radius).add(new Vector3f(right).mul(Mth.sin(angle) * radius));
    }

    /** Red and white streaks around anyone holding Sogetsu. */
    private static void aura(PoseStack p, Vec3 cam, Player pl, float partial, float time, boolean streaks) {
        p.pushPose();
        move(p, pl.getPosition(partial), cam);
        ground(p, INNER, .04F, 1.35F, time * 4, .55F);
        if (streaks) for (int i = 0; i < 6; i++) {
            float a = time * .13F + i * Mth.TWO_PI / 6, y = (time * .045F + i / 6F) % 1;
            beam(p, true, color(190 * (1 - y), i % 2 == 0 ? 0xFF1228 : 0xFFF0F0),
                    at(Mth.cos(a) * .9F, y * 1.9F, Mth.sin(a) * .9F),
                    at(Mth.cos(a + .35F) * .9F, y * 1.9F + .45F, Mth.sin(a + .35F) * .9F), .05F);
        }
        p.popPose();
    }

    private static void sphere(PoseStack p, boolean glow, int argb, float r) {
        if (r <= .02F) return;
        for (int i = 0; i < 10; i++) for (int j = 0; j < 16; j++) {
            float a = -Mth.HALF_PI + i * Mth.PI / 10, b = a + Mth.PI / 10;
            float c = j * Mth.TWO_PI / 16, d = c + Mth.TWO_PI / 16;
            quad(p, glow, argb, dome(r, a, c), dome(r, a, d), dome(r, b, d), dome(r, b, c));
        }
    }

    /** The giant sword of light; angle 90 degrees is straight up, 0 is straight ahead. */
    private static void lightBlade(PoseStack p, Vector3f from, float angle, float length, float width, float alpha, float t) {
        if (alpha <= .01F) return;
        Vector3f dir = at(0, Mth.sin(angle), Mth.cos(angle));
        Vector3f tip = new Vector3f(dir).mul(length).add(from);
        beam(p, true, color(60 * alpha, 0xFF0018), from, tip, width * 3);
        beam(p, true, color(150 * alpha, 0xFF1028), from, tip, width * 1.5F);
        beam(p, true, color(255 * alpha, 0xFFE4E4), from, tip, width * .42F);
        Vector3f side = at(1, 0, 0), up = new Vector3f(dir).cross(side).normalize();
        for (int strand = 0; strand < 3; strand++) {
            Vector3f last = null;
            for (int i = 0; i <= 36; i++) {
                float s = i / 36F, a = s * 14 - t * .55F + strand * Mth.TWO_PI / 3, r = width * 1.5F * (1 - s * .6F);
                Vector3f next = new Vector3f(dir).mul(s * length).add(from)
                        .add(new Vector3f(side).mul(Mth.cos(a) * r)).add(new Vector3f(up).mul(Mth.sin(a) * r));
                if (last != null) beam(p, true, color(170 * alpha, 0xFF3048), last, next, .12F);
                last = next;
            }
        }
    }

    private static void disc(PoseStack p, float y, float r, int argb) {
        for (int i = 0; i < 32; i++) {
            float a = i * Mth.TWO_PI / 32, b = a + Mth.TWO_PI / 32;
            quad(p, false, argb, at(0, y, 0), at(Mth.cos(a) * r, y, Mth.sin(a) * r), at(Mth.cos(b) * r, y, Mth.sin(b) * r), at(0, y, 0));
        }
    }

    /** The Grim Reaper: skull, hood, torn robe, and bony arms that hold and swing the scythe. Faces -Z. */
    private static void reaper(PoseStack p, MultiBufferSource items, float size, float t) {
        float swing = ramp(t, 53, 63);
        p.scale(size, size, size);
        p.mulPose(Axis.XP.rotationDegrees(-16 * swing)); // lunges with the cut
        float turn = t * .03F, c = Mth.cos(turn) * .62F, s = Mth.sin(turn) * .62F;
        sprite(p, INNER, at(0, .8F, .4F), at(c, s, 0), at(-s, c, 0), .75F); // halo of death
        for (int i = 0; i < 2; i++) { // two cloak layers in the wind
            p.pushPose();
            p.translate(0, 6 / 16F, 2.5F / 16);
            p.mulPose(Axis.XP.rotationDegrees(-4 - 9 * i - 7 * Mth.sin(t * .09F + i * 2) - 14 * swing));
            p.mulPose(Axis.ZP.rotationDegrees(3 * Mth.sin(t * .07F + i * 3)));
            p.scale(1 + .12F * i, 1 + .06F * i, 1);
            sword(p, items, EvilGod.REAPER_CLOAK.get(), 1);
            p.popPose();
        }
        p.pushPose();
        sword(p, items, EvilGod.REAPER_BODY.get(), 1);
        p.popPose();
        float gape = Math.max(ramp(t, 22, 30) * (1 - ramp(t, 42, 50)), swing); // the jaw drops
        p.pushPose();
        p.translate(0, 10.4F / 16, .2F / 16);
        p.mulPose(Axis.XP.rotationDegrees(-4 - 26 * gape));
        sword(p, items, EvilGod.REAPER_JAW.get(), 1);
        p.popPose();
        float angle = (-62 * (1 - swing) + 118 * swing) * Mth.DEG_TO_RAD;
        Vector3f grip = at(0, 1, -10), along = at(-Mth.sin(angle) * 7, Mth.cos(angle) * 7, 0);
        arm(p, items, at(6.2, 5.6, .4), new Vector3f(grip).add(along));
        arm(p, items, at(-6.2, 5.6, .4), new Vector3f(grip).sub(along));
        if (t > 12) {
            p.pushPose();
            p.translate(grip.x / 16, grip.y / 16, grip.z / 16);
            p.mulPose(Axis.ZP.rotation(angle));
            sword(p, items, EvilGod.SCYTHE.get(), 1.15F * ramp(t, 12, 28));
            p.popPose();
        }
        float flare = .55F + .2F * Mth.sin(t * .6F) + .45F * swing;
        for (int side = -1; side <= 1; side += 2) { // burning eyes
            Vector3f eye = at(side * .9 / 16, 12.05 / 16, -2.7 / 16);
            beam(p, true, color(230 * flare, 0xFF1020), new Vector3f(eye).add(-.06F, 0, 0), new Vector3f(eye).add(.06F, 0, 0), .035F);
            beam(p, true, color(130 * flare, 0xFF2030), eye, new Vector3f(eye).add(side * .12F, .1F + .02F * Mth.sin(t), .05F), .018F);
        }
        for (int i = 0; i < 16; i++) { // black mist under the robe
            float a = i * Mth.TWO_PI / 16 + t * .03F, h = (t * .02F + i * .37F) % 1;
            beam(p, false, (int) (170 * (1 - h)) << 24 | 0x08040A, at(Mth.cos(a) * .6F, -1.45 + h * .8, Mth.sin(a) * .45F),
                    at(Mth.cos(a + .5F) * .75F, -1.3 + h * .8, Mth.sin(a + .5F) * .55F), .1F);
        }
    }

    private static void arm(PoseStack p, MultiBufferSource items, Vector3f shoulder, Vector3f hand) {
        Vector3f reach = new Vector3f(hand).sub(shoulder);
        float length = reach.length();
        p.pushPose();
        p.translate(shoulder.x / 16, shoulder.y / 16, shoulder.z / 16);
        p.mulPose(new Quaternionf().rotationTo(new Vector3f(0, -1, 0), reach.normalize()));
        p.scale(1, length / 15, 1);
        sword(p, items, EvilGod.REAPER_ARM.get(), 1);
        p.popPose();
    }

    /** Faint grid so the invisible floor of the void can be read. */
    private static void voidFloor(PoseStack p, Vec3 cam) {
        p.pushPose();
        double gx = Math.floor(cam.x / 4) * 4, gz = Math.floor(cam.z / 4) * 4;
        move(p, new Vec3(gx, 1.01, gz), cam);
        for (int i = -8; i <= 8; i++) {
            beam(p, true, color(70 - Math.abs(i) * 7, 0xFF0A20), at(i * 4, 0, -32), at(i * 4, 0, 32), .05F);
            beam(p, true, color(70 - Math.abs(i) * 7, 0xFF0A20), at(-32, 0, i * 4), at(32, 0, i * 4), .05F);
        }
        p.popPose();
    }

    public static void voidSky(PoseStack p, float time) {
        Draw.begin();
        float r = 80;
        for (int i = 0; i < 8; i++) for (int j = 0; j < 16; j++) {
            float a = -Mth.HALF_PI + i * Mth.PI / 8, b = a + Mth.PI / 8, c = j * Mth.TWO_PI / 16, d = c + Mth.TWO_PI / 16;
            int shade = i < 4 ? 0xFF070003 : i == 4 ? 0xFF1C0208 : 0xFF0D0105;
            quad(p, false, shade, dome(r, a, c), dome(r, a, d), dome(r, b, d), dome(r, b, c));
        }
        RandomSource seed = RandomSource.create(1234);
        for (int i = 0; i < 16; i++) { // cracks across the sky
            float a = seed.nextFloat() * 1.2F - .2F, c = seed.nextFloat() * Mth.TWO_PI;
            float pulse = .55F + .45F * Mth.sin(time * .04F + i);
            Vector3f last = dome(70, a, c);
            for (int k = 0; k < 9; k++) {
                a += (seed.nextFloat() - .4F) * .14F;
                c += (seed.nextFloat() - .5F) * .2F;
                Vector3f next = dome(70, a, c);
                beam(p, true, color(120 * pulse, 0xFF0A20), last, next, 1.3F * (1 - k / 10F));
                beam(p, true, color(220 * pulse, 0xFFD0D0), last, next, .22F * (1 - k / 10F));
                last = next;
            }
        }
        for (int i = 0; i < 90; i++) { // drifting shards
            float c = seed.nextFloat() * Mth.TWO_PI + time * .0015F, a = seed.nextFloat() * 1.5F - .5F, s = .15F + seed.nextFloat() * .5F;
            Vector3f at = dome(55, a, c);
            box(p, true, color(150, i % 5 == 0 ? 0xFFFFFF : 0xC00018), at.x - s * .3F, at.y - s, at.z - s * .3F, at.x + s * .3F, at.y + s, at.z + s * .3F);
        }
        float turn = time * .15F * Mth.DEG_TO_RAD, k = Mth.cos(turn) * 34, m = Mth.sin(turn) * 34;
        sprite(p, OUTER, at(0, 60, 0), at(k, 0, m), at(m, 0, -k), .55F);
        sprite(p, INNER, at(0, 59, 0), at(k, 0, -m), at(-m, 0, -k), .55F);
        Draw.flush(false);
    }

    /** A jagged tear in the air; local +Z goes through it. */
    private static void rift(PoseStack p, float t, float open, long seedValue) {
        if (open <= .01F) return;
        float tall = 3.6F * Math.min(1, open * 2.5F), wide = 1.15F * ramp(open, .3F, 1);
        RandomSource seed = RandomSource.create(seedValue);
        int n = 22;
        Vector3f[] left = new Vector3f[n + 1], right = new Vector3f[n + 1];
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, half = wide * (float) Math.pow(Mth.sin(u * Mth.PI), .8);
            float bend = .18F * Mth.sin(u * 7) + (seed.nextFloat() - .5F) * .22F;
            float jl = (seed.nextFloat() - .4F) * .38F * Mth.sin(u * Mth.PI), jr = (seed.nextFloat() - .4F) * .38F * Mth.sin(u * Mth.PI);
            float live = .04F * Mth.sin(t * .5F + i * 1.9F);
            left[i] = at(bend - half - jl * open + live, u * tall, 0);
            right[i] = at(bend + half + jr * open + live, u * tall, 0);
        }
        for (int i = 0; i < n; i++) {
            quad(p, false, 0xFF050002, left[i], right[i], right[i + 1], left[i + 1]);
            for (Vector3f[] edge : new Vector3f[][]{left, right}) {
                beam(p, true, color(110, 0xFF0014), edge[i], edge[i + 1], .34F);
                beam(p, true, color(220, 0xFF2038), edge[i], edge[i + 1], .13F);
                beam(p, true, color(255, 0xFFE0E0), edge[i], edge[i + 1], .04F);
            }
        }
        for (int i = 0; i < 16; i++) { // cracks spreading into the air
            Vector3f[] edge = i % 2 == 0 ? left : right;
            Vector3f from = edge[1 + seed.nextInt(n - 1)];
            float dx = (i % 2 == 0 ? -1 : 1) * (.2F + seed.nextFloat() * .5F), dy = seed.nextFloat() - .5F;
            Vector3f mid = new Vector3f(from).add(dx * open, dy * open, 0);
            Vector3f end = new Vector3f(mid).add(dx * .7F * open, (seed.nextFloat() - .5F) * open, 0);
            beam(p, true, color(200, 0xFF1028), from, mid, .05F);
            beam(p, true, color(140, 0xFF1028), mid, end, .025F);
        }
        for (int i = 0; i < 36; i++) { // matter being dragged in
            float life = (t * .03F + i / 36F) % 1, a = i * 2.4F, r = 3.2F * (1 - life) * open;
            float x = Mth.cos(a) * r, y = tall * .5F + Mth.sin(a) * r, z = Mth.sin(i * 1.7F) * 1.6F * (1 - life), s = .05F * (1 - life) + .015F;
            box(p, true, color(255 * life, i % 4 == 0 ? 0xFFFFFF : 0xFF1830), x - s, y - s, z - s, x + s, y + s, z + s);
        }
        float a = t * .08F, k = Mth.cos(a) * wide * .85F, m = Mth.sin(a) * wide * .85F;
        sprite(p, INNER, at(0, tall * .5F, 0), at(k, m * 1.5F, 0), at(-m, k * 1.5F, 0), .55F * open);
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
                    for (int s = 0; s <= 0; s++) {
                        ItemStack sword = new ItemStack(EvilGod.KAI.get());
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
            case Arts.CRESCENT -> {
                move(p, f.pos, cam);
                float yaw = f.yaw * Mth.DEG_TO_RAD, pitch = f.extra * Mth.DEG_TO_RAD;
                Vector3f dir = at(-Mth.sin(yaw) * Mth.cos(pitch), -Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
                Vector3f side = at(Mth.cos(yaw), 0, Mth.sin(yaw));
                Vector3f lean = new Vector3f(side).cross(dir).normalize();
                side.mul(.9F).add(lean.mul(.43F));
                for (int ghost = 0; ghost < 5; ghost++) {
                    float where = t - ghost * .9F;
                    if (where < 0) continue;
                    float alpha = (1 - ghost * .2F) * (1 - ramp(t, 17, 22));
                    Vector3f c = new Vector3f(dir).mul(where * 1.6F - 3.4F);
                    p.pushPose();
                    p.translate(c.x, c.y, c.z);
                    arc(p, side, dir, 3.4F, 2.5F, 1.5F, color(alpha * 160, 0xFF0A20));
                    arc(p, side, dir, 3.45F, 2.3F, .5F, color(alpha * 255, 0xFFF2F2));
                    p.popPose();
                }
            }
            case Arts.STORM -> {
                Player owner = owner(f);
                move(p, owner == null ? f.pos : owner.getPosition(t % 1), cam);
                float out = ramp(t, 10, 36), fade = 1 - ramp(t, 34, 42);
                circle(p, .08F, 8.5F * ramp(t, 0, 24), t * 3, fade);
                for (int i = 0; i < 12; i++) {
                    float deg = i * 30 + t * 17, rad = deg * Mth.DEG_TO_RAD, r = 1.5F + 5.8F * out;
                    p.pushPose();
                    p.translate(Mth.cos(rad) * r, 1.1F + .25F * Mth.sin(t * .4F + i), Mth.sin(rad) * r);
                    p.mulPose(Axis.YP.rotationDegrees(-deg));
                    p.mulPose(Axis.ZP.rotationDegrees(-90));
                    sword(p, items, EvilGod.KAI.get(), 1.15F * fade);
                    p.popPose();
                }
                for (int i = 0; i < 4; i++) {
                    float a = t * .55F + i * Mth.HALF_PI;
                    Vector3f x = at(Mth.cos(a), .12F * Mth.sin(a * 2), Mth.sin(a)), z = at(-Mth.sin(a), 0, Mth.cos(a));
                    p.pushPose();
                    p.translate(0, .5F + i * .35F, 0);
                    arc(p, x, z, 2 + 5.5F * out, 1.9F, .7F, color(150 * fade, i % 2 == 0 ? 0xFF1228 : 0xFFE8E8));
                    p.popPose();
                }
            }
            case Arts.DASH -> {
                move(p, f.pos.add(0, 1, 0), cam);
                float len = f.extra / 10F, fade = 1 - ramp(t, 14, 24);
                Vector3f dir = at(ahead.x, 0, ahead.z), side = at(-ahead.z, 0, ahead.x);
                beam(p, true, color(130 * fade, 0xFF1830), at(0, 0, 0), new Vector3f(dir).mul(len), .9F);
                beam(p, true, color(255 * fade, 0xFFFFFF), at(0, 0, 0), new Vector3f(dir).mul(len), .1F);
                for (int k = 0; k * 2.2F <= len + 1; k++) {
                    if (t < 3 + k * .8F) break;
                    Vector3f c = new Vector3f(dir).mul(k * 2.2F);
                    for (int s = -1; s <= 1; s += 2) {
                        Vector3f a = new Vector3f(side).mul(2.3F * s).add(0, 1.9F, 0).add(c);
                        Vector3f b = new Vector3f(side).mul(-2.3F * s).add(0, -1.1F, 0).add(c);
                        beam(p, true, color(170 * fade, 0xFF0A20), a, b, .42F);
                        beam(p, true, color(255 * fade, 0xFFF0F0), a, b, .09F);
                    }
                }
            }
            case Arts.FALL -> {
                move(p, f.pos, cam);
                float fade = 1 - ramp(t, 40, 50);
                circle(p, .1F, 10 * ramp(t, 0, 15), t * 2, fade);
                for (int i = 0; i < 9; i++) {
                    float k = Mth.clamp((t - (i == 0 ? 8 : i * .7F)) / 14, 0, 1);
                    if (k <= 0) continue;
                    float a = i * Mth.TWO_PI / 8, r = i == 0 ? 0 : 6, size = i == 0 ? 6 : 3;
                    float x = Mth.cos(a) * r, z = Mth.sin(a) * r, y = 30 * (1 - k * k);
                    beam(p, true, color(70 * fade, 0xFF2038), at(x, 0, z), at(x, y + size * 2, z), size * .25F);
                    p.pushPose();
                    p.translate(x, y + size * 1.2F, z);
                    p.mulPose(Axis.YP.rotationDegrees(-i * 45));
                    p.mulPose(Axis.XP.rotationDegrees(180));
                    sword(p, items, EvilGod.KAI.get(), size * fade);
                    p.popPose();
                }
                if (t >= 22) {
                    float w = t - 22;
                    wall(p, w * .9F, 4 * fade, color(150 * fade, 0xFF1228));
                    wall(p, w * .55F, 7 * fade, color(110 * fade, 0xFFE0E0));
                    if (t < 34) bolts(p, t, 7, 9, 22);
                }
            }
            case Dominion.OVERWRITE -> {
                move(p, f.pos, cam);
                float tall = Math.max(1, f.extra / 10F), fade = 1 - ramp(t, 56, 70);
                circle(p, .06F, (1.5F + tall) * ramp(t, 0, 10), t * 5, fade);
                for (int k = 0; k < 3; k++) { // erase rings sweeping down the target
                    float scan = (t * .06F + k / 3F) % 1;
                    p.pushPose();
                    p.translate(0, (tall + .6F) * (1 - scan), 0);
                    wall(p, tall * .55F + .35F, .09F, color(235 * fade, k == 1 ? 0xFFFFFF : 0xFF1030));
                    p.popPose();
                }
                RandomSource noise = RandomSource.create((long) (t / 2));
                for (int i = 0; i < 9; i++) {
                    float y = noise.nextFloat() * (tall + .4F), x = noise.nextFloat() - .5F, w = .3F + noise.nextFloat() * tall * .7F;
                    box(p, true, color(150 * fade, i % 3 == 0 ? 0xFFFFFF : 0xFF1030), x - w, y, x - .03F, x + w * .3F, y + .06F, x + .03F);
                }
                RandomSource seed = RandomSource.create(f.caster * 31L + 5);
                for (int i = 0; i < 70; i++) { // the body breaks into blocks and drifts away
                    float x = (seed.nextFloat() - .5F) * tall * .7F, y = seed.nextFloat() * tall, z = (seed.nextFloat() - .5F) * tall * .7F;
                    float go = Math.max(0, t - 18 - (1 - y / tall) * 24);
                    if (go <= 0) continue;
                    float size = .09F * (1 - ramp(go, 14, 34));
                    y += go * .09F;
                    x += Mth.sin(go * .2F + i) * go * .02F;
                    z += Mth.cos(go * .2F + i) * go * .02F;
                    box(p, i % 2 == 0, i % 2 == 0 ? 0xE0FF1030 : 0xFF14040A, x - size, y - size, z - size, x + size, y + size, z + size);
                }
                if (t > 46) wall(p, (t - 46) * .5F, .4F, color(200 * fade, 0xFF1030));
            }
            case Dominion.TIMESTOP -> {
                move(p, f.pos, cam);
                float fade = 1 - ramp(t, 185, 200), size = ramp(t, 0, 24);
                float turned = 9 * (1 - (float) Math.exp(-t / 14F)); // the clock grinds to a halt
                ground(p, OUTER, .08F, 24 * size, turned * 40, fade);
                ground(p, INNER, .12F, 13 * size, -turned * 70, fade);
                for (int hand = 0; hand < 2; hand++) {
                    float a = turned * (hand == 0 ? 1 : .35F), length = hand == 0 ? 12 * size : 7 * size;
                    beam(p, true, color(220 * fade, 0xFFF0F0), at(0, .25F, 0), at(Mth.cos(a) * length, .25F, Mth.sin(a) * length), .25F);
                }
                if (t < 30) wall(p, t * 1.4F, 6, color(130 * (1 - t / 30), 0xFFE0E0));
                RandomSource seed = RandomSource.create(99);
                for (int i = 0; i < 110; i++) { // shards hanging motionless in the air
                    float a = seed.nextFloat() * Mth.TWO_PI, r = 3 + seed.nextFloat() * 20, y = .5F + seed.nextFloat() * 9;
                    float x = Mth.cos(a) * r * size, z = Mth.sin(a) * r * size, s = .04F + seed.nextFloat() * .09F;
                    box(p, true, color(190 * fade, i % 3 == 0 ? 0xFFFFFF : 0xFF2038), x - s * .4F, y - s * 2, z - s * .4F, x + s * .4F, y + s * 2, z + s * .4F);
                }
            }
            case Dominion.ABYSS -> {
                move(p, f.pos, cam);
                float grow = ramp(t, 0, 36), collapse = ramp(t, 74, 82);
                float core = 2.6F * grow * (1 - collapse) * (1 + .06F * Mth.sin(t * .8F));
                if (t < 82) {
                    sphere(p, false, 0xFF060006, core);
                    sphere(p, true, 0x50FF1030, core * 1.14F);
                    for (int ring = 0; ring < 2; ring++) {
                        p.pushPose();
                        p.mulPose(Axis.ZP.rotationDegrees(ring == 0 ? 22 : -38));
                        ground(p, ring == 0 ? OUTER : INNER, 0, core * (ring == 0 ? 3.1F : 2.3F), t * (ring == 0 ? 9 : -13), 1);
                        p.popPose();
                    }
                    for (int i = 0; i < 48; i++) {
                        float life = (t * .03F + i * .137F) % 1, a = i * 2.4F + life * 5, r = 16 * (1 - life) * grow + core;
                        float y = Mth.sin(i * 1.9F) * 5 * (1 - life), s = .08F + (i % 4) * .05F;
                        float x = Mth.cos(a) * r, z = Mth.sin(a) * r;
                        box(p, false, i % 3 == 0 ? 0xFF7A0A18 : 0xFF1A0C12, x - s, y - s, z - s, x + s, y + s, z + s);
                        beam(p, true, 0x80FF1830, at(x, y, z), at(Mth.cos(a - .45F) * (r + 1.3F), y * 1.12F, Mth.sin(a - .45F) * (r + 1.3F)), .08F);
                    }
                } else {
                    float w = t - 82, fade = 1 - ramp(t, 88, 105);
                    sphere(p, true, color(120 * fade, 0xFF2038), w * .9F);
                    sphere(p, true, color(200 * (1 - ramp(w, 0, 8)), 0xFFF0F0), w * .45F);
                    p.translate(0, -4, 0);
                    wall(p, w * 1.3F, 2.5F, color(190 * fade, 0xFF1030));
                    if (t < 96) bolts(p, t, 10, 11, 18);
                }
            }
            case Arts.EXCALIBUR -> {
                move(p, f.pos, cam);
                p.mulPose(Axis.YP.rotationDegrees(-f.yaw)); // local +Z is forward
                float charge = ramp(t, 4, 42), swing = ramp(t, 44, 52), fade = 1 - ramp(t, 66, 86);
                float angle = (Mth.HALF_PI + .12F) * (1 - swing * swing);
                Vector3f hands = at(0, 2.3F - 1.1F * swing, .2F + .6F * swing);
                float length = 4 + 44 * charge, width = .3F + 1.6F * charge;
                lightBlade(p, hands, angle, length, width, fade, t);
                if (t > 44 && t < 60) // after images of the swing
                    for (int k = 1; k <= 4; k++)
                        lightBlade(p, hands, Math.min(angle + k * .22F, Mth.HALF_PI + .12F), length, width * .7F,
                                (1 - k * .2F) * (1 - ramp(t, 52, 60)), t);
                circle(p, .06F, 5 * charge, t * 4, fade);
                if (t < 46) { // red light streaming into the sword
                    RandomSource seed = RandomSource.create(17);
                    for (int i = 0; i < 110; i++) {
                        float a = seed.nextFloat() * Mth.TWO_PI, r = 4 + seed.nextFloat() * 10, y = seed.nextFloat() * 9;
                        float go = (t * .04F + seed.nextFloat()) % 1;
                        Vector3f from = at(Mth.cos(a) * r, y, Mth.sin(a) * r);
                        Vector3f to = new Vector3f(hands).add(0, seed.nextFloat() * length * .35F, 0);
                        beam(p, true, color(230 * go, i % 5 == 0 ? 0xFFD0D0 : 0xFF1028),
                                new Vector3f(from).lerp(to, go * go), new Vector3f(from).lerp(to, Math.min(1, go * go + .09F)), .09F);
                    }
                }
                if (t >= 50) {
                    float w = t - 50, gone = 1 - ramp(t, 60, 86);
                    quad(p, true, color(150 * gone, 0xFF1028), at(-3.5, .1, 0), at(3.5, .1, 0), at(1.5, .1, 48), at(-1.5, .1, 48));
                    for (int i = 0; i < 9; i++) {
                        p.pushPose();
                        p.translate(0, 0, 4 + i * 5.3F);
                        wall(p, .5F + w * .45F, 5 * gone, color(130 * gone, i % 2 == 0 ? 0xFF1830 : 0xFFB0B0));
                        p.popPose();
                    }
                    for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 16; i++) {
                        float z = 2 + i * 3, h = (2.5F + 2 * Mth.sin(i * 2.3F)) * gone;
                        beam(p, true, color(200 * gone, 0xFF1028), at(s * 1.2F, 0, z), at(s * (2.2F + w * .12F), h, z + 1.5F), .28F);
                    }
                }
            }
            case Death.DEATH -> {
                move(p, f.pos, cam);
                p.mulPose(Axis.YP.rotationDegrees(-f.yaw)); // +Z points away from the caster
                float tall = Math.max(1, f.extra / 10F), in = ramp(t, 0, 28), fade = 1 - ramp(t, 82, 108);
                disc(p, .05F, (2 + tall * 1.5F) * in, color(225 * fade, 0x050005));
                circle(p, .09F, (2.5F + tall * 1.5F) * in, -t * 2, fade);
                float bind = ramp(t, 8, 26);
                for (int i = 0; i < 6 && t < 60 && bind > 0; i++) { // chains
                    float a = i * Mth.TWO_PI / 6 + .3F, r = 2.5F + tall;
                    Vector3f from = at(Mth.cos(a) * r, .05, Mth.sin(a) * r);
                    Vector3f to = new Vector3f(from).lerp(at(0, tall * (.3F + .1F * i), 0), bind);
                    beam(p, false, 0xFF1A0A10, from, to, .12F);
                    beam(p, true, 0xA0FF0A20, from, to, .05F);
                }
                float k = Math.max(2.3F, tall * 1.4F) * .95F, rise = ramp(t, 4, 26);
                if (rise > 0 && fade > 0) {
                    p.pushPose(); // floats up out of the pool, sinks back at the end
                    p.translate(0, k * (1.42F + (rise - 1) * 2.6F - (1 - fade) * 3.2F) + .14F * Mth.sin(t * .11F), 1.2F + tall * .5F);
                    reaper(p, items, k, t);
                    p.popPose();
                }
                if (t > 56 && t < 78) {
                    float a = 1 - ramp(t, 63, 78), radius = 3 + tall;
                    Vector3f up = at(-.55F, -.83F, 0), right = at(.83F, -.55F, 0);
                    p.pushPose();
                    p.translate(.55F * radius, tall * .5F + .83F * radius, 0);
                    arc(p, right, up, radius, 2.4F, 1.5F, color(210 * a, 0xFF0A20));
                    arc(p, right, up, radius + .06F, 2.2F, .45F, color(255 * a, 0xFFF4F4));
                    p.popPose();
                }
                if (t >= 60) {
                    float w = t - 60, flash = 1 - ramp(w, 0, 16);
                    for (int s = -1; s <= 1; s += 2)
                        beam(p, true, color(255 * flash, 0xFFFFFF), at(-4 * s, tall * .5F + 3, 0), at(4 * s, tall * .5F - 3, 0), .3F);
                    wall(p, .5F + w * .4F, .45F, color(210 * fade, 0xFF0A20));
                    RandomSource seed = RandomSource.create(41);
                    for (int i = 0; i < 36; i++) { // the soul leaving
                        float a = seed.nextFloat() * Mth.TWO_PI + w * .12F, r = seed.nextFloat() * (1 + w * .03F);
                        float y = seed.nextFloat() * tall + w * (.05F + seed.nextFloat() * .12F);
                        Vector3f from = at(Mth.cos(a) * r, y, Mth.sin(a) * r);
                        beam(p, true, color(220 * fade, i % 3 == 0 ? 0xFF2038 : 0xF0F0FF), from, new Vector3f(from).add(0, .45F, 0), .07F);
                    }
                }
            }
            case Death.MORPH -> {
                move(p, f.pos, cam);
                if (f.extra == 1) { // back to the sword
                    float k = Math.min(1, t / 18);
                    wall(p, .6F + 1.6F * k, 2.5F, color(140 * (1 - k), 0xFFF0F0));
                    circle(p, .06F, 1 + 2 * k, t * 6, 1 - k);
                } else {
                    float fade = 1 - ramp(t, 42, 55), tight = 1 - .75F * ramp(t, 14, 32);
                    circle(p, .07F, 3.8F * ramp(t, 0, 12), t * 5, fade);
                    for (int s = 0; s < 6 && t < 36; s++) {
                        Vector3f last = null;
                        for (int i = 0; i <= 18; i++) {
                            float a = i * .36F + s * Mth.TWO_PI / 6 + t * .28F, r = 2.6F * tight;
                            Vector3f next = at(Mth.cos(a) * r, i * .2F * ramp(t, 0, 16), Mth.sin(a) * r);
                            if (last != null) beam(p, true, color(170 * (i / 18F), s % 2 == 0 ? 0xFF0A20 : 0x90001A), last, next, .1F);
                            last = next;
                        }
                    }
                    RandomSource seed = RandomSource.create(23);
                    for (int i = 0; i < 40; i++) {
                        float a = seed.nextFloat() * Mth.TWO_PI + t * .2F, r = (1 + seed.nextFloat() * 3) * tight;
                        float y = seed.nextFloat() * 4, z = .05F + seed.nextFloat() * .07F;
                        float x = Mth.cos(a) * r, d = Mth.sin(a) * r;
                        box(p, true, color(220 * fade, i % 4 == 0 ? 0xFFFFFF : 0xFF1028), x - z, y - z * 3, d - z, x + z, y + z * 3, d + z);
                    }
                    if (t > 8 && t < 32) { // the scythe forms above, spins, drops into the hand
                        float drop = ramp(t, 25, 32);
                        p.pushPose();
                        p.translate(0, 4.4F - 3.1F * drop, 0);
                        p.mulPose(Axis.YP.rotationDegrees(t * t * 1.5F));
                        p.mulPose(Axis.ZP.rotationDegrees(90 * (1 - drop)));
                        sword(p, items, EvilGod.SCYTHE.get(), 1.8F * ramp(t, 8, 20) - .9F * drop);
                        p.popPose();
                    }
                    if (t >= 32) {
                        wall(p, (t - 32) * .4F, 3.5F * fade, color(190 * fade, 0xFF0A20));
                        if (t < 40) bolts(p, t, 6, 3, 9);
                    }
                }
            }
            case TheEnd.END -> {
                move(p, f.pos, cam);
                float fade = 1 - ramp(t, 90, 115), in = ramp(t, 0, 30);
                circle(p, .08F, 12 * in, t * 3, fade);
                ground(p, OUTER, .12F, 30 * in, -t * 1.5F, .6F * fade);
                RandomSource noise = RandomSource.create((long) (t / 3));
                for (int i = 0; i < 90 * in; i++) { // the world breaking up
                    float a = noise.nextFloat() * Mth.TWO_PI, r = 3 + noise.nextFloat() * 30, y = noise.nextFloat() * 18;
                    float x = Mth.cos(a) * r, z = Mth.sin(a) * r, wide = .2F + noise.nextFloat() * 1.6F;
                    box(p, true, color(150 * fade, i % 4 == 0 ? 0xFFFFFF : 0xFF0A20),
                            x - wide, y, z - .05F, x + wide, y + .08F + noise.nextFloat() * .35F, z + .05F);
                }
                if (t >= 50) {
                    float w = t - 50;
                    sphere(p, true, color(110 * (1 - ramp(w, 0, 30)), 0xFF1028), w * 1.6F);
                    wall(p, w * 1.8F, 14 * fade, color(180 * fade, 0xFF0A20));
                    wall(p, w * 1.2F, 22 * fade, color(120 * fade, 0xFFF0F0));
                    if (t < 72) bolts(p, t, 14, 28, 34);
                }
            }
            case Realm.RIFT -> {
                move(p, f.pos, cam);
                p.mulPose(Axis.YP.rotationDegrees(-f.yaw));
                float open = f.extra == 0 ? ramp(t, 0, 22) * (1 - ramp(t, 380, 400)) : 1 - ramp(t, 0, 20);
                rift(p, f.extra == 0 ? t : t + 40, open, f.caster * 31L + 7);
                circle(p, .05F, 2.2F * open, t, .8F * open);
            }
            case Realm.BANISH -> {
                move(p, f.pos, cam);
                p.mulPose(Axis.YP.rotationDegrees(-f.yaw));
                float open = ramp(t, 0, 14) * (1 - ramp(t, 52, 74)), range = f.extra;
                p.pushPose();
                p.translate(0, -3.2F, 0);
                p.scale(1.8F, 1.8F, 1.8F);
                rift(p, t, open, 99);
                p.popPose();
                RandomSource seed = RandomSource.create(7);
                for (int i = 0; i < 100 && t < 40; i++) { // everything nearby streaming into the tear
                    float a = seed.nextFloat() * Mth.TWO_PI, far = 4 + seed.nextFloat() * (range - 4), high = seed.nextFloat() * 5 - 2.4F;
                    float q = (t * .035F + seed.nextFloat()) % 1, q2 = Math.min(1, q + .07F);
                    float r = far * (1 - q * q), r2 = far * (1 - q2 * q2);
                    beam(p, true, color(230 * q * open, i % 4 == 0 ? 0xFFD0D0 : 0xFF1028),
                            at(Mth.cos(a + q * 4) * r, high * (1 - q), Mth.sin(a + q * 4) * r),
                            at(Mth.cos(a + q2 * 4) * r2, high * (1 - q2), Mth.sin(a + q2 * 4) * r2), .14F);
                }
                for (int i = 0; i < 3; i++) { // rings closing in
                    float q = (t * .04F + i / 3F) % 1;
                    p.pushPose();
                    p.translate(0, -2.4F, 0);
                    wall(p, range * (1 - q) * .6F + 1, .25F, color(190 * q * open, 0xFF1028));
                    p.popPose();
                }
            }
            default -> {}
        }
        p.popPose();
    }
}
