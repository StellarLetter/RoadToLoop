package me.stellarletter.enchants.shelf;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Location;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.InventoryHolder;

import java.util.ArrayList;
import java.util.List;

public final class SpecialShelfContainer implements Container {
    /** 模组客户端沿用旧版单格书架面板，ShelfScreen 仍按槽位 0 映射。 */
    public static final int MOD_CLIENT_BOOK_SLOT = 0;
    /** 无模组客户端使用原版单行箱子：有效槽位放在正中间。 */
    public static final int VANILLA_BOOK_SLOT = 4;

    private static final int SIZE = 9;
    private static final String LEFT_HINT = "请放置在中间>>>";
    private static final String RIGHT_HINT = "<<<请放置在中间";

    private final ServerLevel level;
    private final BlockPos pos;
    private final int bookSlot;
    private final boolean hintSlots;

    public SpecialShelfContainer(ServerLevel level, BlockPos pos, int bookSlot) {
        if (bookSlot < 0 || bookSlot >= SIZE) {
            throw new IllegalArgumentException("bookSlot out of range: " + bookSlot);
        }
        this.level = level;
        this.pos = pos.immutable();
        this.bookSlot = bookSlot;
        // 只有无模组客户端的正中间槽位布局才用玻璃板占位；模组客户端其余槽位保持为空。
        this.hintSlots = bookSlot == VANILLA_BOOK_SLOT;
    }

    public BlockPos pos() {
        return pos;
    }

    public int bookSlot() {
        return bookSlot;
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        return !store().hasBook(pos);
    }

    @Override
    public ItemStack getItem(int slot) {
        if (slot == bookSlot) {
            return store().getBook(pos);
        }
        if (hintSlots && slot >= 0 && slot < SIZE) {
            return hintStack(slot);
        }
        return ItemStack.EMPTY;
    }

    /** 占位用的紫色玻璃板：左侧四格指向中间，右侧四格指向中间。 */
    private static ItemStack hintStack(int slot) {
        ItemStack stack = new ItemStack(Items.STAINED_GLASS_PANE.purple());
        String name = slot < VANILLA_BOOK_SLOT ? LEFT_HINT : RIGHT_HINT;
        stack.set(DataComponents.CUSTOM_NAME,
                Component.literal(name).withStyle(style -> style.withItalic(false)));
        return stack;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot != bookSlot || amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack current = store().getBook(pos);
        if (current.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = current.split(Math.min(amount, current.getCount()));
        store().setBook(pos, current);
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot != bookSlot) {
            return ItemStack.EMPTY;
        }
        return store().takeBook(pos);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == bookSlot) {
            store().setBook(pos, stack);
        }
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setChanged() {
        // SpecialShelfStore marks itself dirty on mutation.
    }

    @Override
    public boolean stillValid(Player player) {
        if (player.level() != level) {
            return false;
        }
        if (!level.getBlockState(pos).is(Blocks.BOOKSHELF)) {
            return false;
        }
        return player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == bookSlot && SpecialBook.isSpecialBook(stack);
    }

    @Override
    public void clearContent() {
        store().clear(pos);
    }

    private SpecialShelfStore store() {
        return SpecialShelfStore.get(level);
    }

    // Paper adds these Bukkit-facing methods to the vanilla Container interface.

    @Override
    public List<ItemStack> getContents() {
        List<ItemStack> contents = new ArrayList<>(SIZE);
        for (int i = 0; i < SIZE; i++) {
            contents.add(getItem(i));
        }
        return contents;
    }

    @Override
    public void onOpen(CraftHumanEntity who) {
    }

    @Override
    public void onClose(CraftHumanEntity who) {
    }

    @Override
    public List<HumanEntity> getViewers() {
        return List.of();
    }

    @Override
    public InventoryHolder getOwner() {
        return null;
    }

    @Override
    public void setMaxStackSize(int size) {
    }

    @Override
    public Location getLocation() {
        return null;
    }
}
