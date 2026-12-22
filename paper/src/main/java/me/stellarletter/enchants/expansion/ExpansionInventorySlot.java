package me.stellarletter.enchants.expansion;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.IntSupplier;

/**
 * Slot shown as part of the inventory screen's expansion area. Slots beyond the current capacity
 * are inactive, so they are neither drawn nor usable, matching the visible area's size.
 */
public class ExpansionInventorySlot extends Slot {
    private final IntSupplier capacity;

    public ExpansionInventorySlot(Container container, int slot, int x, int y, IntSupplier capacity) {
        super(container, slot, x, y, Slot.Section.INVENTORY);
        this.capacity = capacity;
    }

    protected boolean usable() {
        int slot = getContainerSlot();
        return slot >= 0 && slot < capacity.getAsInt();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return usable() && !stack.isEmpty();
    }

    @Override
    public boolean mayPickup(Player player) {
        return usable();
    }

    @Override
    public boolean isActive() {
        return usable();
    }
}
