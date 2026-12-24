package com.evilgod;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

public class SogetsuItem extends SwordItem {
    public SogetsuItem() {
        super(Tiers.NETHERITE, 8, -2.0F, new Item.Properties().fireResistant().rarity(Rarity.EPIC));
    }

    @Override
    public Component getName(ItemStack stack) { return Glitch.name(); }

    @Override
    public boolean isDamageable(ItemStack stack) { return false; }
}
