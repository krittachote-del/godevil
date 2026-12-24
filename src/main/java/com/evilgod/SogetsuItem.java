package com.evilgod;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

public class SogetsuItem extends SwordItem {
    private final String label;

    public SogetsuItem(String label) {
        super(Tiers.NETHERITE, 8, -2.0F, new Item.Properties().fireResistant().rarity(Rarity.EPIC));
        this.label = label;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return com.evilgod.client.SwordPose.pose(entity);
            }
        });
    }

    @Override
    public Component getName(ItemStack stack) { return Glitch.name(label); }

    @Override
    public boolean isDamageable(ItemStack stack) { return false; }
}
