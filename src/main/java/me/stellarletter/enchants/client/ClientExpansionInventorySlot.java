package me.stellarletter.enchants.client;

import me.stellarletter.enchants.expansion.ExpansionInventorySlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.IntSupplier;

/**
 * Client counterpart of the expansion slot. Besides the capacity it also requires the survival
 * inventory screen to be open: CreativeModeInventoryScreen wraps every slot of the player's
 * inventory menu and would otherwise render (and allow using) the expansion slots in its own tab.
 */
public final class ClientExpansionInventorySlot extends ExpansionInventorySlot {
    public ClientExpansionInventorySlot(Container container, int slot, int x, int y, IntSupplier capacity) {
        super(container, slot, x, y, capacity);
    }

    private static boolean onInventoryScreen() {
        return Minecraft.getInstance().gui.screen() instanceof InventoryScreen;
    }

    @Override
    protected boolean usable() {
        return onInventoryScreen() && super.usable();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return onInventoryScreen() && super.mayPlace(stack);
    }

    @Override
    public boolean mayPickup(Player player) {
        return onInventoryScreen() && super.mayPickup(player);
    }

    @Override
    public boolean isActive() {
        return onInventoryScreen() && super.isActive();
    }
}
