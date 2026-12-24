package com.evilgod;

import net.minecraft.world.item.*;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(EvilGod.ID)
public class EvilGod {
    public static final String ID = "evilgod";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<Item> SOGETSU = ITEMS.register("sogetsu", SogetsuItem::new);
    // second blade shown while Sogetsu is held; never obtainable on its own
    public static final RegistryObject<Item> ECHO = ITEMS.register("sogetsu_echo", SogetsuItem::new);

    public EvilGod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        bus.addListener(this::tabs);
        Net.register();
    }

    private void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.COMBAT) e.accept(SOGETSU.get());
    }
}
