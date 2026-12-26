package com.evilgod.client;

import com.evilgod.Arts;
import com.evilgod.Realm;
import com.evilgod.TheEnd;
import com.evilgod.Death;
import com.evilgod.Dominion;
import com.evilgod.Net;
import com.evilgod.Skills;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public class ClientState {
    public static int ticks;
    public static int armed = -1;
    public static float shake;
    private static Object lastLevel;

    public static String skillKey(int slot) {
        return "skill.evilgod." + (slot == 7 ? "rift" : slot == 8 ? "banish" : String.valueOf(slot));
    }
    public static final int[] artReady = new int[5];
    public static final Map<Integer, Look> LOOKS = new HashMap<>();
    public static final List<Effect> FX = new ArrayList<>();

    public static class Look {
        public boolean demon;
        public int form;
        public float rightSince = -1000, leftSince = -1000;
    }

    public static class Effect {
        public final int type, caster, extra, life;
        public final Vec3 pos;
        public final float yaw, start;
        Effect(Net.Fx m, int life) {
            type = m.type(); caster = m.caster(); extra = m.extra(); this.life = life;
            pos = new Vec3(m.x(), m.y(), m.z());
            yaw = m.yaw(); start = ticks;
        }
        public float age(float partial) { return ticks + partial - start; }
    }

    public static void onState(Net.State m) {
        Look l = LOOKS.computeIfAbsent(m.id(), k -> new Look());
        if (m.form() >= 2 && l.form < 2) l.rightSince = ticks;
        if (m.form() >= 3 && l.form < 3) l.leftSince = ticks;
        if (!m.demon()) FX.removeIf(f -> f.type == Skills.SUMMON && f.caster == m.id());
        l.demon = m.demon();
        l.form = m.form();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && m.id() == mc.player.getId() && (!m.demon() || m.form() < 3 && armed >= 4)) armed = -1;
    }

    public static void onFx(Net.Fx m) {
        int life = switch (m.type()) {
            case Skills.SUMMON -> 1300;
            case Skills.LUCIFER -> 250 + m.extra();
            case Skills.HALF -> 110;
            case Skills.FULL -> 170;
            case Arts.CRESCENT -> 22;
            case Arts.STORM -> 42;
            case Arts.DASH -> 24;
            case Arts.FALL -> 50;
            case Dominion.OVERWRITE -> 70;
            case Dominion.TIMESTOP -> 200;
            case Dominion.ABYSS -> 105;
            case Arts.EXCALIBUR -> 86;
            case Death.DEATH -> 110;
            case Death.MORPH -> m.extra() == 0 ? 55 : 18;
            case TheEnd.END -> 115;
            case Realm.RIFT -> m.extra() == 0 ? 400 : 20;
            case Realm.BANISH -> 62;
            default -> 40;
        };
        if (m.type() == Skills.CLAIM) FX.removeIf(f -> f.type == Skills.SUMMON && f.caster == m.caster());
        if (m.type() == Realm.RIFT) FX.removeIf(f -> f.type == Realm.RIFT && f.caster == m.caster());
        Effect effect = new Effect(m, life);
        FX.add(effect);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && m.caster() == mc.player.getId()) {
            int length = switch (m.type()) {
                case Skills.SUMMON -> 120;
                case Skills.LUCIFER -> 190 + Math.min(m.extra(), 60);
                case Skills.HALF -> 110;
                case Skills.FULL -> 170;
                case Dominion.OVERWRITE -> 70;
                case Dominion.TIMESTOP -> 45;
                case Dominion.ABYSS -> 95;
                case Arts.EXCALIBUR -> 80;
                case Death.DEATH -> 100;
                case Death.MORPH -> m.extra() == 0 ? 50 : 0;
                case TheEnd.END -> 95;
                case Realm.BANISH -> 48;
                default -> 0;
            };
            if (length > 0) Cutscene.start(effect, length);
        }
    }

    /** True when the local player's floating swords can be taken. */
    public static boolean claimReady() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        for (Effect f : FX)
            if (f.type == Skills.SUMMON && f.caster == mc.player.getId() && f.age(0) >= 102) return true;
        return false;
    }

    public static void tick() {
        ticks++;
        if (Minecraft.getInstance().level != lastLevel) { // effects belong to the dimension they were made in
            lastLevel = Minecraft.getInstance().level;
            FX.clear();
        }
        shake *= 0.82F;
        Minecraft mc = Minecraft.getInstance();
        for (Effect f : FX) { // camera shake on the heavy hits
            int age = (int) f.age(0);
            boolean hit = f.type == Arts.FALL && age == 22 || f.type == Arts.DASH && age == 5
                    || f.type == Skills.LUCIFER && age == 160 || f.type == Arts.EXCALIBUR && age >= 50 && age < 58
                    || f.type == TheEnd.END && age >= 50 && age < 60 || f.type == Death.DEATH && age == 60 || f.type == Death.MORPH && f.extra == 0 && age == 32
                    || f.type == Dominion.OVERWRITE && age == 48 || f.type == Dominion.ABYSS && age == 82;
            if (hit && mc.player != null && mc.player.position().distanceTo(f.pos) < 48) shake = 1;
        }
        FX.removeIf(f -> f.age(0) > f.life);
    }

    public static void reset() {
        Cutscene.stop();
        FX.clear();
        LOOKS.clear();
        armed = -1;
        shake = 0;
        Arrays.fill(artReady, 0);
    }
}
