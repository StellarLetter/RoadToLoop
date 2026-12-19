package me.stellarletter.enchants.enchant;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SpecialProtectionTest {
    @Test
    void vanillaCapStillAppliesWithoutSpecialProtection() {
        assertEquals(20.0F, SpecialProtection.apply(20.0F, 20.0F, 0.0F, 0.95D), 1.0E-4F);
        // 原版保护升到 VI/VII 后 EPF 仍按 20 封顶，不能突破 80%。
        assertEquals(20.0F, SpecialProtection.apply(20.0F, 40.0F, 0.0F, 0.95D), 1.0E-4F);
    }

    @Test
    void specialProtectionAddsBeyondVanillaCap() {
        // 原版 80% + 特殊保护 I 的 5% = 95% 之前的 85%：伤害 100 -> 15。
        assertEquals(15.0F, SpecialProtection.apply(20.0F, 20.0F, 0.05F, 0.95D), 1.0E-4F);
        // 原版保护超过 EPF 20 的部分仍不计入，只有特殊保护突破。
        assertEquals(15.0F, SpecialProtection.apply(20.0F, 40.0F, 0.05F, 0.95D), 1.0E-4F);
    }

    @Test
    void newCapClampsTotalProtection() {
        assertEquals(10.0F, SpecialProtection.apply(20.0F, 20.0F, 0.5F, 0.9D), 1.0E-4F);
    }

    @Test
    void resistanceIsKeptMultiplicative() {
        // 抗性 40% 后伤害 60；原版保护 EPF 20 -> 80%（12）；特殊保护 +5% -> 85%（9）。
        assertEquals(9.0F, SpecialProtection.apply(12.0F, 20.0F, 0.05F, 0.95D), 1.0E-4F);
    }

    @Test
    void specialProtectionWorksWithoutVanillaProtection() {
        assertEquals(85.0F, SpecialProtection.apply(100.0F, 0.0F, 0.15F, 0.95D), 1.0E-4F);
    }

    @Test
    void noSpecialValueLeavesVanillaResultUnchanged() {
        assertEquals(37.5F, SpecialProtection.apply(37.5F, 8.0F, 0.0F, 0.95D), 1.0E-4F);
    }
}
