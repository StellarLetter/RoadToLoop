package me.stellarletter.enchants.cost;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ItemCostsTest {
    @Test
    void romanNumerals() {
        assertEquals("I", ItemCosts.roman(1));
        assertEquals("II", ItemCosts.roman(2));
        assertEquals("IV", ItemCosts.roman(4));
        assertEquals("V", ItemCosts.roman(5));
        assertEquals("IX", ItemCosts.roman(9));
        assertEquals("XIV", ItemCosts.roman(14));
        assertEquals("4000", ItemCosts.roman(4000));
    }
}
