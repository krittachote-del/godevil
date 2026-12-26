package com.evilgod.client;

import com.evilgod.Arts;
import com.evilgod.Death;
import com.evilgod.TheEnd;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Player arm animations for Excalibur and the scythe. */
public class SwordPose {
    public static final HumanoidModel.ArmPose EXCALIBUR = HumanoidModel.ArmPose.create("EVILGOD_EXCALIBUR", true,
            (model, entity, hand) -> {
                float t = age(entity, Arts.EXCALIBUR);
                float x;
                if (t < 14) x = Mth.lerp(ease(t / 14), -0.4F, -2.3F);
                else if (t < 44) x = -2.3F - 0.06F * Mth.sin(t * 1.3F);
                else x = Mth.lerp(ease((t - 44) / 7), -2.3F, -0.25F);
                both(model.rightArm, x, 1);
                both(model.leftArm, x, -1);
            });

    public static final HumanoidModel.ArmPose SCYTHE = HumanoidModel.ArmPose.create("EVILGOD_SCYTHE", true,
            (model, entity, hand) -> {
                float e = age(entity, TheEnd.END);
                if (e >= 0) { // raise the scythe high, then bring it down
                    float high = Mth.lerp(ease(e / 24), -0.4F, -2.9F);
                    float x = Mth.lerp(ease((e - 46) / 6), high, -0.5F);
                    both(model.rightArm, x, 1);
                    both(model.leftArm, x, -1);
                    return;
                }
                float d = age(entity, Death.DEATH);
                if (d >= 0) { // wind up over the shoulder, then one wide cut
                    float wind = ease(d / 30), cut = ease((d - 54) / 8);
                    float x = Mth.lerp(cut, Mth.lerp(wind, -0.4F, -2.3F), -1.0F);
                    float y = Mth.lerp(cut, -0.9F * wind, 1.0F);
                    both(model.rightArm, x, 1);
                    both(model.leftArm, x, -1);
                    model.rightArm.yRot = y;
                    model.leftArm.yRot = y;
                } else { // reach for the scythe as it forms
                    float t = age(entity, Death.MORPH);
                    float up = ease(t / 14) * (1 - ease((t - 34) / 12));
                    model.rightArm.xRot = Mth.lerp(up, -0.3F, -3.0F);
                    model.leftArm.zRot = -1.1F * up;
                }
            });

    private static float ease(float x) {
        float k = Mth.clamp(x, 0, 1);
        return k * k * (3 - 2 * k);
    }

    private static void both(ModelPart part, float x, int side) {
        part.xRot = x;
        part.yRot = 0;
        part.zRot = -0.38F * side * Mth.cos(x); // bring both hands together
    }

    private static float age(LivingEntity entity, int type) {
        for (ClientState.Effect f : ClientState.FX)
            if (f.type == type && f.caster == entity.getId() && !(type == Death.MORPH && f.extra == 1))
                return f.age(Minecraft.getInstance().getFrameTime());
        return -1;
    }

    public static HumanoidModel.ArmPose pose(LivingEntity entity) {
        float t = age(entity, Arts.EXCALIBUR);
        if (t >= 0 && t < 70) return EXCALIBUR;
        float d = age(entity, Death.DEATH), m = age(entity, Death.MORPH);
        float end = age(entity, TheEnd.END);
        return end >= 0 && end < 80 || d >= 0 && d < 90 || m >= 0 && m < 46 ? SCYTHE : null;
    }
}
