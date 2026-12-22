package me.stellarletter.enchants.expansion;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.bukkit.Location;
import org.bukkit.craftbukkit.entity.CraftHumanEntity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.InventoryHolder;

import java.util.ArrayList;
import java.util.List;

public final class ExpansionContainer implements Container {
    private final ServerPlayer player;

    public ExpansionContainer(ServerPlayer player) {
        this.player = player;
    }

    public ServerPlayer player() {
        return player;
    }

    @Override
    public int getContainerSize() {
        return ExpansionData.SIZE;
    }

    public boolean isUsable(int slot) {
        return slot >= 0 && slot < ExpansionStorage.capacity(player);
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < ExpansionStorage.capacity(player); i++) {
            if (!ExpansionStorage.getItem(player, i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return isUsable(slot) ? ExpansionStorage.getItem(player, slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (!isUsable(slot) || amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack current = ExpansionStorage.getItem(player, slot);
        if (current.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = current.split(Math.min(amount, current.getCount()));
        ExpansionStorage.setItem(player, slot, current);
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (!isUsable(slot)) {
            return ItemStack.EMPTY;
        }
        ItemStack current = ExpansionStorage.getItem(player, slot).copy();
        ExpansionStorage.setItem(player, slot, ItemStack.EMPTY);
        return current;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (isUsable(slot)) {
            ExpansionStorage.setItem(player, slot, stack);
        }
    }

    @Override
    public void setChanged() {
        // Storage is immutable and writes through to the attachment.
    }

    @Override
    public boolean stillValid(Player p) {
        return p == player && player.isAlive();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isUsable(slot) && !stack.isEmpty();
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < ExpansionData.SIZE; i++) {
            ExpansionStorage.setItem(player, i, ItemStack.EMPTY);
        }
    }

    @Override
    public int getMaxStackSize() {
        return 64;
    }

    // Paper adds these Bukkit-facing methods to the vanilla Container interface.

    @Override
    public List<ItemStack> getContents() {
        List<ItemStack> contents = new ArrayList<>(ExpansionData.SIZE);
        for (int i = 0; i < ExpansionData.SIZE; i++) {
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
