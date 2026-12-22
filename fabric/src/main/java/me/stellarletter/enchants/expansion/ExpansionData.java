package me.stellarletter.enchants.expansion;

import com.mojang.serialization.Codec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Nine extra inventory slots, persisted per player. */
public record ExpansionData(List<ItemStack> items) {
    public static final int SIZE = 9;
    public static final ExpansionData EMPTY = new ExpansionData(nineEmpty());

    public static final Codec<ExpansionData> CODEC = ItemStack.OPTIONAL_CODEC.listOf().xmap(
            ExpansionData::new,
            ExpansionData::items
    );

    public ExpansionData {
        List<ItemStack> normalized = new ArrayList<>(SIZE);
        for (int i = 0; i < SIZE; i++) {
            normalized.add(i < items.size() ? items.get(i).copy() : ItemStack.EMPTY);
        }
        items = List.copyOf(normalized);
    }

    private static List<ItemStack> nineEmpty() {
        List<ItemStack> list = new ArrayList<>(SIZE);
        for (int i = 0; i < SIZE; i++) {
            list.add(ItemStack.EMPTY);
        }
        return list;
    }

    public ExpansionData withItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SIZE) {
            return this;
        }
        List<ItemStack> copy = new ArrayList<>(items);
        copy.set(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
        return new ExpansionData(copy);
    }
}
