package me.stellarletter.enchants.shelf;

import me.stellarletter.enchants.ModInfo;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Vanilla bookshelves have no block entity, so the one-book shelf slot is persisted in a
 * per-dimension SavedData keyed by block position.
 */
public final class SpecialShelfStore extends SavedData {
    private record Entry(BlockPos pos, ItemStack stack) {
        private static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
                ItemStack.CODEC.fieldOf("stack").forGetter(Entry::stack)
        ).apply(instance, Entry::new));
    }

    private static final Codec<SpecialShelfStore> CODEC = Entry.CODEC.listOf().xmap(
            SpecialShelfStore::new,
            SpecialShelfStore::entries
    );

    public static final SavedDataType<SpecialShelfStore> TYPE = new SavedDataType<>(
            ModInfo.id("special_shelves"),
            SpecialShelfStore::new,
            CODEC,
            DataFixTypes.LEVEL
    );

    private final Map<BlockPos, ItemStack> books = new HashMap<>();

    public SpecialShelfStore() {
    }

    private SpecialShelfStore(List<Entry> entries) {
        for (Entry entry : entries) {
            if (SpecialBook.isSpecialBook(entry.stack())) {
                books.put(entry.pos(), entry.stack().copyWithCount(1));
            }
        }
    }

    private List<Entry> entries() {
        List<Entry> result = new ArrayList<>(books.size());
        for (Map.Entry<BlockPos, ItemStack> entry : books.entrySet()) {
            result.add(new Entry(entry.getKey(), entry.getValue()));
        }
        return result;
    }

    public static SpecialShelfStore get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean hasBook(BlockPos pos) {
        ItemStack stack = books.get(pos);
        return stack != null && SpecialBook.isSpecialBook(stack);
    }

    public ItemStack getBook(BlockPos pos) {
        ItemStack stack = books.get(pos);
        if (stack == null) {
            return ItemStack.EMPTY;
        }
        return stack.copy();
    }

    public void setBook(BlockPos pos, ItemStack stack) {
        if (stack.isEmpty() || !SpecialBook.isSpecialBook(stack)) {
            if (books.remove(pos) != null) {
                setDirty();
            }
            return;
        }
        ItemStack copy = stack.copyWithCount(1);
        ItemStack old = books.put(pos, copy);
        if (old == null || !ItemStack.matches(old, copy)) {
            setDirty();
        }
    }

    public ItemStack takeBook(BlockPos pos) {
        ItemStack removed = books.remove(pos);
        if (removed != null) {
            setDirty();
            return removed;
        }
        return ItemStack.EMPTY;
    }

    public void clear(BlockPos pos) {
        if (books.remove(pos) != null) {
            setDirty();
        }
    }

    public java.util.Set<BlockPos> positions() {
        return books.keySet();
    }
}
