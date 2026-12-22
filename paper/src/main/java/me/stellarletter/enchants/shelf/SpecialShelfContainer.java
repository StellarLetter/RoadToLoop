package me.stellarletter.enchants.shelf;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Location;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.InventoryHolder;

import java.util.ArrayList;
import java.util.List;

public final class SpecialShelfContainer implements Container {
    private final ServerLevel level;
    private final BlockPos pos;

    public SpecialShelfContainer(ServerLevel level, BlockPos pos) {
        this.level = level;
        this.pos = pos.immutable();
    }

    public BlockPos pos() {
        return pos;
    }

    @Override
    public int getContainerSize() {
        return 9;
    }

    @Override
    public boolean isEmpty() {
        return !store().hasBook(pos);
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot == 0 ? store().getBook(pos) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot != 0 || amount <= 0) {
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
        if (slot != 0) {
            return ItemStack.EMPTY;
        }
        return store().takeBook(pos);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == 0) {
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
        return slot == 0 && SpecialBook.isSpecialBook(stack);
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
        List<ItemStack> contents = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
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
