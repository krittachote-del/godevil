package com.evilgod.client;

import com.evilgod.EvilGod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** The sky of the void: black, cracked with red light. */
public class VoidSky extends DimensionSpecialEffects {
    public VoidSky() { super(Float.NaN, false, SkyType.NONE, false, true); }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) { return new Vec3(0.06, 0, 0.012); }

    @Override
    public boolean isFoggyAt(int x, int z) { return false; }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partial, PoseStack pose, Camera camera,
                             Matrix4f projection, boolean foggy, Runnable setupFog) {
        WorldFx.voidSky(pose, ticks + partial);
        return true;
    }

    @Mod.EventBusSubscriber(modid = EvilGod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class Register {
        @SubscribeEvent
        public static void effects(RegisterDimensionSpecialEffectsEvent e) {
            e.register(new ResourceLocation(EvilGod.ID, "void"), new VoidSky());
        }
    }
}
