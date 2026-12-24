package com.evilgod;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingSwapItemsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One real Sogetsu; while it is held, a temporary second blade fills the off hand. */
@Mod.EventBusSubscriber(modid = EvilGod.ID)
public class Twin {
    public static boolean isEcho(ItemStack s) { return s.is(EvilGod.ECHO.get()); }

    private static Item echoFor(ItemStack main) {
        return main.is(EvilGod.SOGETSU.get()) ? EvilGod.ECHO.get() : null;
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        boolean wanted = p.isAlive() && !p.isSpectator() && p.containerMenu == p.inventoryMenu
                && echoFor(p.getMainHandItem()) != null;
        if (wanted && !p.getOffhandItem().is(echoFor(p.getMainHandItem()))) equip(p, echoFor(p.getMainHandItem()));
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (isEcho(inv.getItem(i)) && !(wanted && i == Inventory.SLOT_OFFHAND)) inv.setItem(i, ItemStack.EMPTY);
        if (isEcho(p.containerMenu.getCarried())) p.containerMenu.setCarried(ItemStack.EMPTY);
        CraftingContainer grid = p.inventoryMenu.getCraftSlots();
        for (int i = 0; i < grid.getContainerSize(); i++)
            if (isEcho(grid.getItem(i))) grid.setItem(i, ItemStack.EMPTY);
    }

    private static void equip(ServerPlayer p, Item echo) {
        if (!p.getOffhandItem().isEmpty() && !isEcho(p.getOffhandItem())) {
            ItemStack moving = p.getOffhandItem().copy();
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.getInventory().add(moving);
            if (!moving.isEmpty()) { // inventory full: keep their off hand item
                p.setItemInHand(InteractionHand.OFF_HAND, moving);
                return;
            }
        }
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(echo));
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof ItemEntity item && isEcho(item.getItem())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void swap(LivingSwapItemsEvent.Hands e) {
        if (isEcho(e.getItemSwappedToMainHand()) || isEcho(e.getItemSwappedToOffHand())) e.setCanceled(true);
    }
}
