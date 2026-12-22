package me.stellarletter.enchants.table;

import me.stellarletter.enchants.shelf.SpecialShelfStore;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Computes the effective enchanting-table shelf count and how many of those 15 are special.
 * Special shelves are counted first: k = min(15, valid special shelves).
 */
public final class ShelfScanner {
    public record ScanResult(int effectiveCount, int specialCount, List<BlockPos> specialPositions) {
        public static final ScanResult EMPTY = new ScanResult(0, 0, List.of());
    }

    private ShelfScanner() {
    }

    public static ScanResult scan(Level level, BlockPos tablePos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return ScanResult.EMPTY;
        }
        SpecialShelfStore store = SpecialShelfStore.get(serverLevel);
        int validShelves = 0;
        int validSpecial = 0;
        List<BlockPos> specialPositions = new ArrayList<>();
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            if (!EnchantingTableBlock.isValidBookShelf(level, tablePos, offset)) {
                continue;
            }
            validShelves++;
            BlockPos shelfPos = tablePos.offset(offset);
            if (store.hasBook(shelfPos)) {
                validSpecial++;
                specialPositions.add(shelfPos);
            }
        }
        return new ScanResult(
                Math.min(15, validShelves),
                Math.min(15, validSpecial),
                specialPositions
        );
    }
}
