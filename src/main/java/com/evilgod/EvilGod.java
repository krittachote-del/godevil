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
    public static final RegistryObject<Item> SOGETSU = sword("sogetsu", "SOGETSU");
    public static final RegistryObject<Item> ECHO = sword("sogetsu_echo", "SOGETSU");
    public static final RegistryObject<Item> KAI = sword("sogetsu_kai", "SOGETSU KAI");

    public static final RegistryObject<Item> SCYTHE = sword("sogetsu_scythe", "DEATH SCYTHE");

    // the *_echo items are the second blade shown while the sword is held
    private static RegistryObject<Item> sword(String id, String label) {
        return ITEMS.register(id, () -> new SogetsuItem(label));
    }

    // meshes of the Grim Reaper, drawn by the Death cutscene (not obtainable)
    public static final RegistryObject<Item> REAPER_BODY = prop("reaper_body"), REAPER_JAW = prop("reaper_jaw"),
            REAPER_CLOAK = prop("reaper_cloak"), REAPER_ARM = prop("reaper_arm");

    private static RegistryObject<Item> prop(String id) {
        return ITEMS.register(id, () -> new Item(new Item.Properties()));
    }

    public EvilGod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        bus.addListener(this::tabs);
        Net.register();
    }

    private void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.COMBAT) {
            e.accept(KAI.get());
            e.accept(SCYTHE.get());
            e.accept(SOGETSU.get());
        }
    }
}
