package me.stellarletter.enchants.enchant;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnchantmentUtilTest {
    @Test
    void roadtoloopNamespaceEnchantmentsAreCustom() {
        assertTrue(EnchantmentUtil.isCustom(Identifier.fromNamespaceAndPath("roadtoloop", "expansion")));
        assertTrue(EnchantmentUtil.isCustom(Identifier.fromNamespaceAndPath("roadtoloop", "homing")));
        assertTrue(EnchantmentUtil.isCustom(Identifier.fromNamespaceAndPath("roadtoloop", "rally")));
        assertFalse(EnchantmentUtil.isCustom(Identifier.withDefaultNamespace("sharpness")));
    }

    @Test
    void levelsAboveTheRegisteredMaximumAreOverLimit() {
        assertFalse(EnchantmentUtil.isOverLimit(3, 3));
        assertFalse(EnchantmentUtil.isOverLimit(1, 3));
        assertTrue(EnchantmentUtil.isOverLimit(4, 3));
    }
}
