package me.stellarletter.enchants.table;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AscensionTableTest {
    private static ResourceKey<Enchantment> vanilla(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace(path));
    }

    @Test
    void protectionSeriesStopsAtSix() {
        assertEquals(6, AscensionTable.targetMax(vanilla("protection")));
        assertEquals(6, AscensionTable.targetMax(vanilla("blast_protection")));
        assertEquals(6, AscensionTable.targetMax(vanilla("projectile_protection")));
        assertEquals(6, AscensionTable.targetMax(vanilla("feather_falling")));
    }

    @Test
    void breachAndPiercingStillReachSeven() {
        assertEquals(7, AscensionTable.targetMax(vanilla("breach")));
        assertEquals(7, AscensionTable.targetMax(vanilla("piercing")));
    }

    @Test
    void fireProtectionWasNeverAnAscensionTarget() {
        assertNull(AscensionTable.targetMax(vanilla("fire_protection")));
    }

    @Test
    void axeAscensionPoolExcludesWeaponEnchantments() {
        // 斧头：只有主要适用（效率、耐久）的升格进池；锋利、亡灵杀手等非主要（武器类）升格被排除。
        assertFalse(AscensionTable.supportsAscension(true, true, false));
        assertTrue(AscensionTable.supportsAscension(true, true, true));
        assertFalse(AscensionTable.supportsAscension(true, false, true));
        // 非斧头物品保持原逻辑：只要 canEnchant 即可。
        assertTrue(AscensionTable.supportsAscension(false, true, false));
        assertFalse(AscensionTable.supportsAscension(false, false, true));
    }
}
