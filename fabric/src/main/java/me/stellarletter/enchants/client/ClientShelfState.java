package me.stellarletter.enchants.client;

import net.minecraft.core.BlockPos;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Client-side copy of the special shelves near the player. A special shelf (a vanilla bookshelf
 * holding a special book) emits red glyphs; glyphs from ordinary shelves keep vanilla colours.
 */
public final class ClientShelfState {
    private static volatile Set<BlockPos> specialShelves = Set.of();

    private ClientShelfState() {
    }

    public static void setShelves(List<BlockPos> shelves) {
        specialShelves = Set.copyOf(new HashSet<>(shelves));
    }

    public static boolean isSpecialShelf(BlockPos pos) {
        return specialShelves.contains(pos);
    }

    /**
     * Vanilla {@code EnchantingTableBlock.animateTick} creates an {@code ENCHANT} particle at the
     * table centre and puts the vector from the table towards its source shelf into the velocity
     * arguments, so the particle actually starts at {@code (x + vx, y + vy, z + vz)} inside that
     * shelf block. Vanilla computes the velocity's horizontal components in float arithmetic, which
     * can land the start exactly on a block boundary; such a boundary belongs to the shelf on its
     * low side, so the shelf is tested as a closed unit box instead of a floored block position.
     */
    public static boolean isSpecialGlyph(double x, double y, double z, double vx, double vy, double vz) {
        double sourceX = x + vx;
        double sourceY = y + vy;
        double sourceZ = z + vz;
        for (BlockPos shelf : specialShelves) {
            if (sourceX >= shelf.getX() && sourceX <= shelf.getX() + 1.0D
                    && sourceY >= shelf.getY() && sourceY <= shelf.getY() + 1.0D
                    && sourceZ >= shelf.getZ() && sourceZ <= shelf.getZ() + 1.0D) {
                return true;
            }
        }
        return false;
    }

    public static void clear() {
        specialShelves = Set.of();
    }
}
