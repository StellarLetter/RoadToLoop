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
}
