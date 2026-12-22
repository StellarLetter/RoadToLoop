package me.stellarletter.enchants.expansion;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Chest-shaped fallback UI for the expansion backpack. A modded client will get a dedicated
 * screen later; the vanilla client uses the standard chest screen.
 */
public final class ExpansionMenu extends ChestMenu {
    private final ExpansionContainer backpack;

    public ExpansionMenu(int syncId, Inventory inventory, ExpansionContainer backpack) {
        super(MenuType.GENERIC_9x1, syncId, inventory, backpack, 1);
        this.backpack = backpack;
        for (int i = 0; i < 9; i++) {
            Slot old = slots.get(i);
            int index = i;
            slots.set(i, new Slot(backpack, index, old.x, old.y, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return backpack.isUsable(index) && !stack.isEmpty();
                }

                @Override
                public boolean mayPickup(Player player) {
                    return backpack.isUsable(index);
                }

                @Override
                public boolean isActive() {
                    return backpack.isUsable(index);
                }
            });
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return backpack.stillValid(player);
    }
}
