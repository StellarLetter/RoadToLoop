package me.stellarletter.enchants.shelf;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Paper-only shelf menu. The vanilla one-row chest menu is reused so no menu type is registered;
 * modded clients keep the old slot 0 layout that {@code ShelfScreen} expects, while no-mod clients
 * get the valid slot in the centre with named purple glass panes filling the other eight slots.
 * Any interaction aimed at a hint slot is cancelled server-side instead of being partially applied,
 * so the vanilla client's prediction is corrected and no item is lost.
 */
public final class SpecialShelfMenu extends ChestMenu {
    private static final int SHELF_SLOTS = 9;

    private final SpecialShelfContainer shelf;
    private final int bookSlot;

    public SpecialShelfMenu(int syncId, Inventory inventory, SpecialShelfContainer shelf) {
        super(MenuType.GENERIC_9x1, syncId, inventory, shelf, 1);
        this.shelf = shelf;
        this.bookSlot = shelf.bookSlot();

        // ChestMenu adds nine unrestricted slots. Replace them with the constrained shelf slots.
        for (int i = 0; i < SHELF_SLOTS; i++) {
            Slot old = slots.get(i);
            int index = i;
            Slot replacement = new Slot(shelf, index, old.x, old.y, Slot.Section.CONTAINER) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return index == bookSlot && SpecialBook.isSpecialBook(stack);
                }

                @Override
                public boolean mayPickup(Player player) {
                    return index == bookSlot;
                }

                @Override
                public boolean isActive() {
                    return index == bookSlot;
                }
            };
            // Replacing the slot bypasses addSlot(), which normally assigns the menu slot index.
            replacement.index = i;
            slots.set(i, replacement);
        }
    }

    private boolean isHintSlot(int slotIndex) {
        return slotIndex >= 0 && slotIndex < SHELF_SLOTS && slotIndex != bookSlot;
    }

    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput containerInput, Player player) {
        // 伪自定义 UI：占位玻璃板不可交互。直接取消而不调用父类，服务端物品状态完全不变；
        // 原版点击处理会把客户端预测当作 remote 状态再做 broadcastChanges，从而把被拒绝的
        // 放置/交换回滚到客户端，不会吞掉玩家手里的物品。
        if (isHintSlot(slotIndex)) {
            return;
        }
        super.clicked(slotIndex, buttonNum, containerInput, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (isHintSlot(slotIndex)) {
            return ItemStack.EMPTY;
        }
        return super.quickMoveStack(player, slotIndex);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot != null && !isHintSlot(slot.index) && super.canDragTo(slot);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        return target != null && !isHintSlot(target.index) && super.canTakeItemForPickAll(carried, target);
    }

    @Override
    public boolean stillValid(Player player) {
        return shelf.stillValid(player);
    }
}
