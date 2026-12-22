package me.stellarletter.enchants.cost;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CostStatusDataTest {
    @Test
    void levelsAndTimersRoundTripThroughCodec() {
        CostStatusData data = CostStatusData.EMPTY
                .withLevel(CostKind.ETERNAL_WEAKNESS, 1)
                .withLevel(CostKind.SCORCH, 2)
                .withScorchTicks(1234)
                .withLevel(CostKind.LIFE_DRAIN, 3)
                .withLifeDrainTicks(99)
                .withLifeDrainReduction(7)
                .withForgettingCurseDay(42L);
        DataResult<JsonElement> encoded = CostStatusData.CODEC.encodeStart(JsonOps.INSTANCE, data);
        CostStatusData decoded = CostStatusData.CODEC.parse(JsonOps.INSTANCE, encoded.getOrThrow()).getOrThrow();
        assertEquals(data, decoded);
        assertTrue(decoded.has(CostKind.SCORCH));
        assertEquals(2, decoded.level(CostKind.SCORCH));
        assertEquals(1234, decoded.scorchTicks());
        assertEquals(7, decoded.lifeDrainReduction());
        assertEquals(42L, decoded.forgettingCurseDay());
    }

    @Test
    void removingLevelClearsPresence() {
        CostStatusData data = CostStatusData.EMPTY.withLevel(CostKind.DECAY, 1);
        assertTrue(data.has(CostKind.DECAY));
        CostStatusData removed = data.withoutLevel(CostKind.DECAY);
        assertFalse(removed.has(CostKind.DECAY));
        assertEquals(CostStatusData.EMPTY, removed);
    }
}
