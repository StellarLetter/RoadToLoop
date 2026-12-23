package me.stellarletter.enchants.ascension;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AscensionRulesTest {
    private static final double DELTA = 1.0E-9D;

    @Test
    void unbreakingChancesMatchRequestedLifetimes() {
        assertEquals(1.0D / 6.0D, AscensionRules.unbreakingConsumeChance(false, 4), DELTA);
        assertEquals(1.0D / 9.0D, AscensionRules.unbreakingConsumeChance(false, 5), DELTA);
        assertEquals(0.50D, AscensionRules.unbreakingConsumeChance(true, 4), DELTA);
        assertEquals(0.35D, AscensionRules.unbreakingConsumeChance(true, 5), DELTA);
        assertEquals(0.0D, AscensionRules.unbreakingConsumeChance(false, 3), DELTA);
    }

    @Test
    void sweepingEdgeAndFireValues() {
        assertEquals(0.15D, AscensionRules.sweepingExpansion(4)[0], DELTA);
        assertEquals(0.25D, AscensionRules.sweepingExpansion(5)[1], DELTA);

        AscensionRules.Burn fireAspectFive = AscensionRules.fireAspectBurn(5);
        assertNotNull(fireAspectFive);
        assertEquals(9.0D, fireAspectFive.dps(), DELTA);
        assertEquals(1.5D, fireAspectFive.bypassDps(), DELTA);
        assertEquals(160, fireAspectFive.durationTicks());
        assertNull(AscensionRules.fireAspectBurn(2));

        AscensionRules.Burn flameThree = AscensionRules.flameBurn(3);
        assertNotNull(flameThree);
        assertEquals(6.0D, flameThree.dps(), DELTA);
        assertEquals(1.0D, flameThree.bypassDps(), DELTA);
        assertEquals(100, flameThree.durationTicks());
        assertNull(AscensionRules.flameBurn(1));
    }

    @Test
    void powerFactorsUseBonusAddedToUnenchantedDamage() {
        assertEquals(3.5D, AscensionRules.powerFactor(6), DELTA);
        assertEquals(6.5D, AscensionRules.powerFactor(7), DELTA);
        assertEquals(12.0D, AscensionRules.powerFactor(8), DELTA);
        assertEquals(23.0D, AscensionRules.powerFactor(9), DELTA);
        assertEquals(1.0D, AscensionRules.powerFactor(5), DELTA);
        assertEquals(3.5D, AscensionRules.vanillaPowerBonus(6), DELTA);
        assertTrue(AscensionRules.isCustomPowerLevel(6));
        assertFalse(AscensionRules.isCustomPowerLevel(5));
    }

    @Test
    void piercingMapsTotalHitCounts() {
        assertEquals(6, AscensionRules.piercingLevel(5));
        assertEquals(8, AscensionRules.piercingLevel(6));
        assertEquals(10, AscensionRules.piercingLevel(7));
        assertEquals(4, AscensionRules.piercingLevel(4));
    }

    @Test
    void lootingTargetsMatchRequestedPercentages() {
        assertEquals(0.08D, AscensionRules.rareChanceTarget(4), DELTA);
        assertEquals(0.15D, AscensionRules.rareChanceTarget(5), DELTA);
        assertEquals(0.85D, AscensionRules.rareSecondChance(4), DELTA);
        assertEquals(0.90D, AscensionRules.rareSecondChance(5), DELTA);
        assertEquals(0.16D, AscensionRules.equipmentChanceTarget(4), DELTA);
        assertEquals(0.24D, AscensionRules.equipmentChanceTarget(5), DELTA);
    }

    @Test
    void knockbackAndPunchDistancesAreReachedBySimulation() {
        assertDistances(AscensionRules.knockbackDistances(3));
        assertDistances(AscensionRules.knockbackDistances(4));
        assertDistances(AscensionRules.knockbackDistances(5));
        assertDistances(AscensionRules.punchDistances(3));
        assertDistances(AscensionRules.punchDistances(4));
        assertDistances(AscensionRules.punchDistances(5));
    }

    private static void assertDistances(double[] distances) {
        double[] velocity = AscensionRules.knockbackVelocity(distances[0], distances[1]);
        double[] result = AscensionRules.simulate(velocity[1], velocity[0]);
        assertEquals(distances[1], result[0], 0.01D);
        assertEquals(distances[0], result[1], 0.05D);
    }
}
