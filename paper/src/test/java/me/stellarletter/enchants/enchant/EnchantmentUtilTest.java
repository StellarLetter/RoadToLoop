package me.stellarletter.enchants.enchant;

import me.stellarletter.enchants.ModInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
    void nullOrEmptyStackHasNoEnchantmentLevel() {
        // 26.4 的 AbstractArrow#getWeaponItem() 对没有记录武器的箭（骷髅/发射器/旧箭）返回 null
        var key = ModInfo.enchantment("homing");
        assertEquals(0, EnchantmentUtil.level(null, null, key));
        assertEquals(0, EnchantmentUtil.level(null, ItemStack.EMPTY, key));
    }

    @Test
    void levelsAboveTheRegisteredMaximumAreOverLimit() {
        assertFalse(EnchantmentUtil.isOverLimit(3, 3));
        assertFalse(EnchantmentUtil.isOverLimit(1, 3));
        assertTrue(EnchantmentUtil.isOverLimit(4, 3));
    }

    @Test
    void specialColorGetsGrayerBelowTheEnchantmentsHighestLevel() {
        // 最高级保持现状亮粉，每低一级灰一档，差 3 级及以上统一最灰档
        assertEquals(0xFF55FF, EnchantmentUtil.specialColor(9, 9));
        assertEquals(0xE264E1, EnchantmentUtil.specialColor(8, 9));
        assertEquals(0xC673C4, EnchantmentUtil.specialColor(7, 9));
        assertEquals(0xA983A6, EnchantmentUtil.specialColor(6, 9));
        assertEquals(0xA983A6, EnchantmentUtil.specialColor(5, 9));
        // 高于最高级按最高级处理
        assertEquals(0xFF55FF, EnchantmentUtil.specialColor(10, 9));
        // 保护（最高 VI）：V 比最高级低 1 级
        assertEquals(0xE264E1, EnchantmentUtil.specialColor(5, 6));
        assertEquals(0xFF55FF, EnchantmentUtil.specialColor(6, 6));
    }
}
