package me.stellarletter.enchants.anvil;

import org.junit.jupiter.api.Test;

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
}
