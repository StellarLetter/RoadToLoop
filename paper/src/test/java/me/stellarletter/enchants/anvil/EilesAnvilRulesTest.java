package me.stellarletter.enchants.anvil;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EilesAnvilRulesTest {
    @Test
    void onlyNonMaxLevelEnchantmentsAreEligible() {
        // 锋利 V 是满级（max 5）：不能用于不兼容合并
        assertFalse(EilesAnvilMenu.isEligible(5, 5));
        assertFalse(EilesAnvilMenu.isEligible(6, 5));
        // 锋利 IV 不是满级：可以
        assertTrue(EilesAnvilMenu.isEligible(4, 5));
        assertTrue(EilesAnvilMenu.isEligible(1, 5));
    }

    @Test
    void singleLevelEnchantmentsRemainEligible() {
        // 多重射击 / 穿透 / 无限 这类 max_level=1 的附魔，满级 1 级仍然可以
        assertTrue(EilesAnvilMenu.isEligible(1, 1));
        assertTrue(EilesAnvilMenu.isEligible(0, 1));
    }

    @Test
    void onlyVanillaNamespaceEnchantmentsCanBeWritten() {
        assertTrue(EilesAnvilMenu.isVanilla(key("minecraft", "sharpness")));
        assertTrue(EilesAnvilMenu.isVanilla(key("minecraft", "protection")));
        // 本模组自定义附魔与其它 mod 新增的附魔都不可经伊莱斯砧写入
        assertFalse(EilesAnvilMenu.isVanilla(key("roadtoloop", "expansion")));
        assertFalse(EilesAnvilMenu.isVanilla(key("roadtoloop", "homing")));
        assertFalse(EilesAnvilMenu.isVanilla(key("roadtoloop", "rally")));
        assertFalse(EilesAnvilMenu.isVanilla(key("roadtoloop", "special_protection")));
        assertFalse(EilesAnvilMenu.isVanilla(key("othermod", "foo")));
    }

    @Test
    void ascendedLevelsAboveVanillaMaxAreNotWritten() {
        // 锋利 IX（升格）不可写入；原版范围内保留
        assertEquals(0, EilesAnvilMenu.resolveLevel(9, 5));
        assertEquals(0, EilesAnvilMenu.resolveLevel(6, 5));
        assertEquals(4, EilesAnvilMenu.resolveLevel(4, 5));
        assertEquals(1, EilesAnvilMenu.resolveLevel(1, 1));
        assertEquals(0, EilesAnvilMenu.resolveLevel(2, 1));
        assertEquals(0, EilesAnvilMenu.resolveLevel(0, 5));
    }

    private static ResourceKey<Enchantment> key(String namespace, String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(namespace, path));
    }
}
