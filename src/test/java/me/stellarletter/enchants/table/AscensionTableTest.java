package me.stellarletter.enchants.table;

import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.enchantment.Enchantment;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AscensionTableTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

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
    void sharpnessAscensionIsNotOfferedOnAxes() {
        Holder<Enchantment> sharpness = VanillaRegistries.createWorldLookup()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(vanilla("sharpness"));
        assertFalse(AscensionTable.supportsAscension(sharpness, true, true),
                "vanilla sharpness accepts axes, but the ascension pool must exclude them");
        assertTrue(AscensionTable.supportsAscension(sharpness, false, true));
        assertFalse(AscensionTable.supportsAscension(sharpness, false, false));
    }
}
