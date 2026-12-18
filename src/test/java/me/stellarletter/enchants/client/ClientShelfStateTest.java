package me.stellarletter.enchants.client;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientShelfStateTest {
    private static final int TABLE_X = 10;
    private static final int TABLE_Y = 64;
    private static final int TABLE_Z = -5;

    @AfterEach
    void clearState() {
        ClientShelfState.clear();
    }

    /** Same arithmetic as vanilla EnchantingTableBlock.animateTick for one glyph. */
    private static boolean glyphFrom(int offsetX, int offsetY, int offsetZ, float jitter) {
        float vx = (float) offsetX + jitter;
        float vy = (float) offsetY - jitter;
        float vz = (float) offsetZ + jitter;
        return ClientShelfState.isSpecialGlyph(
                TABLE_X + 0.5D, TABLE_Y + 2.0D, TABLE_Z + 0.5D,
                (double) vx - 0.5D, (double) vy - 1.0D, (double) vz - 0.5D
        );
    }

    @Test
    void everyJitterBelongsToItsSourceShelfIncludingFloatBoundaryRounding() {
        int[][] offsets = {{-2, 0, -2}, {2, 0, 2}, {-2, 1, 1}, {0, 1, -2}, {2, 0, -1}, {-2, -1, 2}};
        float[] jitters = {0.0F, Float.MIN_VALUE, 0.25F, 0.5F, 0.999F, Math.nextDown(1.0F)};
        for (int[] offset : offsets) {
            BlockPos shelf = new BlockPos(TABLE_X + offset[0], TABLE_Y + offset[1], TABLE_Z + offset[2]);
            ClientShelfState.setShelves(List.of(shelf));
            for (float jitter : jitters) {
                assertTrue(glyphFrom(offset[0], offset[1], offset[2], jitter),
                        "offset " + offset[0] + "," + offset[1] + "," + offset[2] + " jitter " + jitter);
            }
        }
    }

    @Test
    void onlyGlyphsFromSpecialShelvesAreRed() {
        BlockPos specialShelf = new BlockPos(TABLE_X - 2, TABLE_Y, TABLE_Z - 2);
        BlockPos ordinaryShelf = new BlockPos(TABLE_X + 2, TABLE_Y, TABLE_Z + 2);
        BlockPos farSpecialShelf = new BlockPos(TABLE_X + 40, TABLE_Y, TABLE_Z);

        ClientShelfState.setShelves(List.of(specialShelf, farSpecialShelf));

        assertTrue(ClientShelfState.isSpecialShelf(specialShelf));
        assertFalse(ClientShelfState.isSpecialShelf(ordinaryShelf));

        assertTrue(glyphFrom(-2, 0, -2, 0.3F));
        assertFalse(glyphFrom(2, 0, 2, 0.3F));
        // A shelf on another table far away does not colour this table's glyphs.
        assertFalse(glyphFrom(2, 0, -1, 0.3F));

        ClientShelfState.clear();
        assertFalse(glyphFrom(-2, 0, -2, 0.3F));
    }

    @Test
    void adjacentSpecialAndOrdinaryShelvesStaysPerShelf() {
        BlockPos specialShelf = new BlockPos(TABLE_X - 2, TABLE_Y, TABLE_Z - 2);
        BlockPos ordinaryNeighbour = new BlockPos(TABLE_X - 1, TABLE_Y, TABLE_Z - 2);
        ClientShelfState.setShelves(List.of(specialShelf));

        assertTrue(glyphFrom(-2, 0, -2, 0.4F));
        assertFalse(glyphFrom(-1, 0, -2, 0.4F));
        assertFalse(ClientShelfState.isSpecialShelf(ordinaryNeighbour));
    }
}
