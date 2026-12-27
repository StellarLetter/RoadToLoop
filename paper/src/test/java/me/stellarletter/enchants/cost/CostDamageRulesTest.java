package me.stellarletter.enchants.cost;

import org.bukkit.GameMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CostDamageRulesTest {
    @Test
    void creativeAndSpectatorSkipCostDamage() {
        assertTrue(CostDamageRules.immuneToCostDamage(GameMode.CREATIVE));
        assertTrue(CostDamageRules.immuneToCostDamage(GameMode.SPECTATOR));
    }

    @Test
    void survivalAndAdventureStillTakeCostDamage() {
        assertFalse(CostDamageRules.immuneToCostDamage(GameMode.SURVIVAL));
        assertFalse(CostDamageRules.immuneToCostDamage(GameMode.ADVENTURE));
    }
}
