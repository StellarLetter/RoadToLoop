package me.stellarletter.enchants.table;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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
}
