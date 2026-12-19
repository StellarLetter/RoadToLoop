package me.stellarletter.enchants.table;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AscensionTableTest {
    @Test
    void invisibilityIsInTheSpecialOfferPool() {
        assertTrue(Arrays.asList(AscensionTable.CUSTOM_ENCHANTMENTS).contains("invisibility"));
    }
}
