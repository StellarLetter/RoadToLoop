package me.stellarletter.enchants.shelf;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Vanilla one-row chest menu used for shelves. Vanilla clients can display and operate slot 0
 * without installing the mod; the remaining eight slots are locked server-side.
 */
public final class SpecialShelfMenu extends ChestMenu {
    private final SpecialShelfContainer shelf;

    public SpecialShelfMenu(int syncId, Inventory inventory, SpecialShelfContainer shelf) {
        super(MenuType.GENERIC_9x1, syncId, inventory, shelf, 1);
        this.shelf = shelf;

        // ChestMenu adds nine unrestricted slots. Replace them with the constrained shelf slots.
        for (int i = 0; i < 9; i++) {
            Slot old = slots.get(i);
            int index = i;
            slots.set(i, new Slot(shelf, index, old.x, old.y, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return index == 0 && SpecialBook.isSpecialBook(stack);
                }

                @Override
                public boolean mayPickup(Player player) {
                    return index == 0;
                }

                @Override
                public boolean isActive() {
                    return index == 0;
                }
            });
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return shelf.stillValid(player);
    }
}
