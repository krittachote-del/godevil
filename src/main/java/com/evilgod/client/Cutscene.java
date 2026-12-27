package com.evilgod.client;

import com.evilgod.Arts;
import com.evilgod.Realm;
import com.evilgod.TheEnd;
import com.evilgod.Death;
import com.evilgod.Dominion;
import com.evilgod.Skills;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.phys.Vec3;

/** Moves an invisible client-only camera along keyframes. */
public class Cutscene {
    // {tick, camRight, camUp, camForward, lookRight, lookUp, lookForward}
    private static final float[][] SUMMON = {
            {0, 2.5F, 3.5F, -4, 0, .2F, 3}, {35, 6, 4.5F, 3, 0, .2F, 3}, {65, 2, 1, 8.5F, 0, 1.2F, 3},
            {95, -2.5F, 2, 7, 0, 2, 3}, {120, -.8F, 2.2F, -3.2F, 0, 1.6F, 3}};
    private static final float[][] LUCIFER = {
            {0, 0, 1.5F, -5, 0, 8, 10}, {40, 2, .8F, -3, 0, 34, 10}, {90, 8, 6, -2, 0, 22, 10},
            {135, 2, 9, 2, 0, 10, 10}, {165, -3, 11, -1, 0, 9.5F, 10}, {200, -18, 20, -22, 0, 4, 4},
            {250, -24, 30, -28, 0, 2, 4}};
    private static final float[][] HALF = {
            {0, 0, 1.4F, 4, 0, 1.2F, 0}, {30, 3.5F, 1.8F, 1.5F, 0, 1.6F, 0}, {60, 3, 2.2F, -3, .8F, 1.6F, 0},
            {85, .3F, 2.5F, 2, 0, 2.1F, 0}, {110, -.8F, .6F, 4.5F, 0, 1.7F, 0}};
    private static final float[][] FULL = {
            {0, 0, 2.2F, -5, 0, 1.6F, 0}, {35, -4, 1.5F, -3, 0, 1.6F, 0}, {62, 0, .5F, 5, 0, 8, -20},
            {100, 0, 1, 6, 0, 12, -25}, {122, 0, 1.7F, 1.6F, 0, 1.65F, 0}, {170, 0, 1.2F, 7, 0, 1.8F, 0}};

    private static final float[][] OVERWRITE = {
            {0, 3, 2, -5, 0, 1, 0}, {25, -4, 2.5F, -2, 0, 1, 0}, {50, -1, 2, -5, 0, 1.2F, 0}, {70, 2, 3, -7, 0, 1, 0}};
    private static final float[][] TIMESTOP = {
            {0, 0, 2, 4, 0, 1.5F, 0}, {20, 7, 5, 6, 0, 1, 0}, {45, 0, 10, -12, 0, 0, 5}};
    private static final float[][] ABYSS = {
            {0, 6, 3, -14, 0, 0, 0}, {40, -11, 5, -11, 0, 0, 0}, {72, -4, 3, -13, 0, 0, 0}, {95, 0, 5, -19, 0, -1, 0}};

    private static final float[][] EXCALIBUR = {
            {0, 2.6F, 1.6F, 3.6F, 0, 1.8F, 0}, {24, 4.5F, .8F, 1, 0, 3.5F, 0}, {42, 5, 4, -7, 0, 5, 5},
            {54, 8, 5, -9, 0, 1, 16}, {80, 9, 7, -10, 0, 1, 18}};

    private static final float[][] DEATH = {
            {0, 2.5F, 1.5F, -5, 0, 2, 0}, {30, -.9F, 5.3F, -2.8F, 0, 5.4F, 2}, {44, 1.6F, 4.6F, -3.4F, 0, 5.1F, 2},
            {53, -1.5F, 3, -10, 0, 3.6F, 1}, {63, 1, 2, -9, 0, 3, 1}, {100, 4, 4, -11, 0, 3, 1}};
    private static final float[][] MORPH = {
            {0, 0, 1.6F, 5, 0, 1.6F, 0}, {18, 4.5F, 2.5F, 2.5F, 0, 2.8F, 0}, {34, -3.5F, 1.2F, 4, 0, 2, 0},
            {50, -.5F, 1.3F, 4.5F, 0, 1.5F, 0}};

    private static final float[][] THE_END = {
            {0, 0, 1.2F, 4, 0, 1.8F, 0}, {30, -3, .6F, 3, 0, 2.5F, 0}, {47, 0, 2, -5, 0, 3, 3},
            {70, 0, 14, -18, 0, 0, 6}, {95, 0, 19, -25, 0, 0, 8}};

    private static final float[][] BANISH = {
            {0, 7, 3, -16, 0, 0, 0}, {28, -11, 5, -12, 0, 0, 0}, {55, 0, 7, -20, 0, 0, 0}};

    private static ClientState.Effect scene;
    private static Marker camera;
    private static CameraType oldType;
    private static int length;

    public static boolean active() { return scene != null; }
    public static ClientState.Effect scene() { return scene; }
    public static int length() { return length; }

    public static void start(ClientState.Effect effect, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (scene == null) oldType = mc.options.getCameraType();
        scene = effect;
        length = ticks;
        camera = new Marker(EntityType.MARKER, mc.level);
        if (effect.type == Arts.EXCALIBUR || effect.type == Death.DEATH || effect.type == Death.MORPH || effect.type == TheEnd.END) EpicBridge.vanillaPose(true);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
    }

    public static void stop() {
        if (scene == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.setCameraEntity(mc.player);
        mc.options.setCameraType(oldType);
        scene = null;
        camera = null;
        EpicBridge.vanillaPose(false);
    }

    public static void frame(float partial) {
        if (scene == null) return;
        Minecraft mc = Minecraft.getInstance();
        float t = scene.age(partial);
        if (t >= length || mc.level == null || mc.player == null || camera.level() != mc.level) { stop(); return; }
        float[][] k = switch (scene.type) {
            case Skills.SUMMON -> SUMMON;
            case Skills.LUCIFER -> LUCIFER;
            case Skills.HALF -> HALF;
            case Dominion.OVERWRITE -> OVERWRITE;
            case Dominion.TIMESTOP -> TIMESTOP;
            case Dominion.ABYSS -> ABYSS;
            case Arts.EXCALIBUR -> EXCALIBUR;
            case Death.DEATH -> DEATH;
            case Death.MORPH -> MORPH;
            case TheEnd.END -> THE_END;
            case Realm.BANISH -> BANISH;
            default -> FULL;
        };
        int i = 0;
        while (i < k.length - 2 && t > k[i + 1][0]) i++;
        float u = Mth.clamp((t - k[i][0]) / (k[i + 1][0] - k[i][0]), 0, 1);
        float[] v = new float[7];
        for (int c = 1; c < 7; c++)
            v[c] = Mth.catmullrom(u, k[Math.max(i - 1, 0)][c], k[i][c], k[i + 1][c], k[Math.min(i + 2, k.length - 1)][c]);
        if (scene.type == Death.DEATH) { // bigger targets get a bigger reaper, so stand further back
            float grow = Math.max(1, scene.extra / 20F);
            for (int c = 1; c < 7; c++) v[c] *= grow;
        }
        Vec3 pos = world(scene, v[1], v[2], v[3]);
        Vec3 d = world(scene, v[4], v[5], v[6]).subtract(pos);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        camera.setPos(pos.x, pos.y, pos.z);
        camera.xo = camera.xOld = pos.x;
        camera.yo = camera.yOld = pos.y;
        camera.zo = camera.zOld = pos.z;
        camera.setYRot(yaw);
        camera.setXRot(pitch);
        camera.yRotO = yaw;
        camera.xRotO = pitch;
        if (mc.getCameraEntity() != camera) mc.setCameraEntity(camera);
    }

    private static Vec3 world(ClientState.Effect e, float right, float up, float forward) {
        float r = e.yaw * Mth.DEG_TO_RAD;
        double sin = Math.sin(r), cos = Math.cos(r);
        return e.pos.add(-cos * right - sin * forward, up, -sin * right + cos * forward);
    }
}
