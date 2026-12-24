package com.evilgod.client;

import com.evilgod.Arts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Two handed overhead raise and downward slash used by Excalibur. */
public class SwordPose {
    public static final HumanoidModel.ArmPose EXCALIBUR = HumanoidModel.ArmPose.create("EVILGOD_EXCALIBUR", true,
            (model, entity, arm) -> {
                float t = age(entity);
                float x;
                if (t < 14) x = Mth.lerp(Mth.clamp(t / 14, 0, 1), -0.4F, -2.3F);
                else if (t < 44) x = -2.3F - 0.06F * Mth.sin(t * 1.3F);
                else x = Mth.lerp(Mth.clamp((t - 44) / 7, 0, 1), -2.3F, -0.25F);
                arm(model.rightArm, x, 1);
                arm(model.leftArm, x, -1);
            });

    private static void arm(ModelPart part, float x, int side) {
        part.xRot = x;
        part.yRot = 0;
        part.zRot = -0.38F * side * Mth.cos(x); // bring both hands together
    }

    private static float age(LivingEntity entity) {
        for (ClientState.Effect f : ClientState.FX)
            if (f.type == Arts.EXCALIBUR && f.caster == entity.getId())
                return f.age(Minecraft.getInstance().getFrameTime());
        return -1;
    }

    public static HumanoidModel.ArmPose pose(LivingEntity entity) {
        float t = age(entity);
        return t >= 0 && t < 70 ? EXCALIBUR : null;
    }
}
