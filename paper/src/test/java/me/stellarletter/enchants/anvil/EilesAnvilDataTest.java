package me.stellarletter.enchants.anvil;

import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EilesAnvilDataTest {
    @Test
    void savedDataCodecRoundTrip() {
        EilesAnvilData data = new EilesAnvilData(List.of(
                new BlockPos(1, 64, 2),
                new BlockPos(-4, 70, 9)
        ));
        var encoded = EilesAnvilData.CODEC.encodeStart(JsonOps.INSTANCE, data);
        EilesAnvilData decoded = EilesAnvilData.CODEC.parse(JsonOps.INSTANCE, encoded.getOrThrow()).getOrThrow();
        assertEquals(Set.of(new BlockPos(1, 64, 2), new BlockPos(-4, 70, 9)), decoded.copySet());
    }

    @Test
    void addAndRemoveUpdateTheSet() {
        EilesAnvilData data = new EilesAnvilData();
        BlockPos pos = new BlockPos(0, 64, 0);
        assertFalse(data.contains(pos));
        data.add(pos);
        assertTrue(data.contains(pos));
        data.remove(pos);
        assertFalse(data.contains(pos));
    }
}
