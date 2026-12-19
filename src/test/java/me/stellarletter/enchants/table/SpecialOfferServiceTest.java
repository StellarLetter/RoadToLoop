package me.stellarletter.enchants.table;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.config.EnchDef;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpecialOfferServiceTest {
    @Test
    void configuredLevelChancesSelectTheOnlyPositiveLevel() {
        EnchDef.Def def = new EnchDef.Def(ModInfo.id("test"), 1, 1.0D, List.of(
                new EnchDef.LevelDef(1, 0.0D, 0.0D),
                new EnchDef.LevelDef(2, 1.0D, 0.0D),
                new EnchDef.LevelDef(3, 0.0D, 0.0D)
        ));
        RandomSource random = RandomSource.create(1234L);
        for (int i = 0; i < 100; i++) {
            assertEquals(2, SpecialOfferService.chooseConfiguredLevel(def, random));
        }
    }

    @Test
    void configuredLevelChancesAreNormalisedAndFollowTheConfiguredSplit() {
        EnchDef.Def def = new EnchDef.Def(ModInfo.id("test"), 1, 1.0D, List.of(
                new EnchDef.LevelDef(1, 1.0D, 0.0D),
                new EnchDef.LevelDef(2, 3.0D, 0.0D)
        ));
        RandomSource random = RandomSource.create(987654321L);
        int[] counts = new int[3];
        int rolls = 4000;
        for (int i = 0; i < rolls; i++) {
            counts[SpecialOfferService.chooseConfiguredLevel(def, random)]++;
        }
        assertTrue(counts[1] > rolls * 0.2 && counts[1] < rolls * 0.3, "level 1 share should be about 25%");
        assertTrue(counts[2] > rolls * 0.7 && counts[2] < rolls * 0.8, "level 2 share should be about 75%");
    }

    @Test
    void configuredLevelChancesWithNoPositiveChanceReturnNone() {
        EnchDef.Def def = new EnchDef.Def(ModInfo.id("test"), 1, 1.0D, List.of(
                new EnchDef.LevelDef(1, 0.0D, 0.05D)
        ));
        assertEquals(-1, SpecialOfferService.chooseConfiguredLevel(def, RandomSource.create(1L)));
    }
}
