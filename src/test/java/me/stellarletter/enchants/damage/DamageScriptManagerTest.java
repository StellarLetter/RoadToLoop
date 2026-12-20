package me.stellarletter.enchants.damage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageScriptManagerTest {
    @TempDir
    Path configDir;

    private DamageScriptManager configured(boolean hotReload) {
        DamageScriptManager manager = new DamageScriptManager();
        manager.configure(configDir, true, "roadtoloop-damage.script",
                true, "roadtoloop-damage-production.script", hotReload);
        return manager;
    }

    @Test
    void generatesDefaultScriptsOnFirstConfigure() throws Exception {
        DamageScriptManager manager = configured(true);

        Path settlement = configDir.resolve("roadtoloop-damage.script");
        Path production = configDir.resolve("roadtoloop-damage-production.script");
        assertTrue(Files.exists(settlement));
        assertTrue(Files.exists(production));
        assertTrue(Files.readString(settlement, StandardCharsets.UTF_8).contains("final_damage"));
        assertTrue(Files.readString(production, StandardCharsets.UTF_8).contains("produced_damage"));

        DamageScriptStatus settlementStatus = manager.status(DamageScriptPhase.SETTLEMENT);
        DamageScriptStatus productionStatus = manager.status(DamageScriptPhase.PRODUCTION);
        assertTrue(settlementStatus.enabled());
        assertTrue(settlementStatus.loaded());
        assertEquals(1L, settlementStatus.revision());
        assertNull(settlementStatus.lastError());
        assertNull(settlementStatus.lastRuntimeError());
        assertTrue(productionStatus.enabled());
        assertTrue(productionStatus.loaded());
        assertEquals(1L, productionStatus.revision());
        assertNull(productionStatus.lastError());
        assertNull(productionStatus.lastRuntimeError());
    }

    @Test
    void tickHotReloadsChangedContentAndKeepsLastGoodOnError() throws Exception {
        DamageScriptManager manager = configured(true);
        Path script = configDir.resolve("roadtoloop-damage.script");

        Files.writeString(script, "final_damage = 7\n", StandardCharsets.UTF_8);
        manager.tick();
        DamageScriptStatus reloaded = manager.status(DamageScriptPhase.SETTLEMENT);
        assertEquals(2L, reloaded.revision());
        assertEquals(7.0D, manager.evaluate(Map.of(), Map.of()).finalDamage(), 1.0E-9);

        Files.writeString(script, "this is not valid\n", StandardCharsets.UTF_8);
        manager.tick();
        DamageScriptStatus failed = manager.status(DamageScriptPhase.SETTLEMENT);
        assertEquals(2L, failed.revision());
        assertNotNull(failed.lastError());
        assertEquals(7.0D, manager.evaluate(Map.of(), Map.of()).finalDamage(), 1.0E-9);
    }

    @Test
    void productionScriptHotReloadsIndependentlyOfSettlement() throws Exception {
        DamageScriptManager manager = configured(true);
        Path production = configDir.resolve("roadtoloop-damage-production.script");

        Files.writeString(production, "produced_damage = 9\n", StandardCharsets.UTF_8);
        manager.tick();
        assertEquals(2L, manager.status(DamageScriptPhase.PRODUCTION).revision());
        assertEquals(1L, manager.status(DamageScriptPhase.SETTLEMENT).revision());
        assertEquals(9.0D, manager.evaluateProduction(Map.of(), Map.of()), 1.0E-9);

        Files.writeString(production, "this is not valid\n", StandardCharsets.UTF_8);
        manager.tick();
        assertEquals(2L, manager.status(DamageScriptPhase.PRODUCTION).revision());
        assertNotNull(manager.status(DamageScriptPhase.PRODUCTION).lastError());
        assertEquals(9.0D, manager.evaluateProduction(Map.of(), Map.of()), 1.0E-9);
    }

    @Test
    void phasesCanBeDisabledSeparately() throws Exception {
        DamageScriptManager manager = new DamageScriptManager();
        manager.configure(configDir, false, "roadtoloop-damage.script",
                true, "roadtoloop-damage-production.script", true);

        assertFalse(manager.isActive(DamageScriptPhase.SETTLEMENT));
        assertTrue(manager.isActive(DamageScriptPhase.PRODUCTION));
        assertFalse(manager.status(DamageScriptPhase.SETTLEMENT).enabled());
        assertTrue(manager.status(DamageScriptPhase.PRODUCTION).enabled());
        assertThrows(DamageScriptException.class, () -> manager.evaluate(Map.of(), Map.of()));
    }

    @Test
    void missingFileAfterLoadKeepsLastValidScript() throws Exception {
        DamageScriptManager manager = configured(true);
        Path script = configDir.resolve("roadtoloop-damage.script");
        Files.writeString(script, "final_damage = 3\n", StandardCharsets.UTF_8);
        manager.tick();

        Files.delete(script);
        manager.tick();
        DamageScriptStatus status = manager.status(DamageScriptPhase.SETTLEMENT);
        assertTrue(status.fileMissing());
        assertTrue(status.loaded());
        assertEquals(3.0D, manager.evaluate(Map.of(), Map.of()).finalDamage(), 1.0E-9);

        manager.reload();
        DamageScriptStatus regenerated = manager.status(DamageScriptPhase.SETTLEMENT);
        assertFalse(regenerated.fileMissing());
        assertTrue(Files.exists(script));
        assertNull(regenerated.lastError());
    }

    @Test
    void productionRuntimeFailureIsRecordedForItsPhaseOnly() throws Exception {
        DamageScriptManager manager = configured(true);
        manager.recordRuntimeFailure(DamageScriptPhase.PRODUCTION,
                new DamageScriptException("产生测试错误", 2, 3));
        assertTrue(manager.status(DamageScriptPhase.PRODUCTION).lastRuntimeError().contains("第 2 行第 3 列"));
        assertNull(manager.status(DamageScriptPhase.SETTLEMENT).lastRuntimeError());
    }

    @Test
    void hotReloadCanBeDisabled() throws Exception {
        DamageScriptManager manager = configured(false);
        Path script = configDir.resolve("roadtoloop-damage.script");

        Files.writeString(script, "final_damage = 11\n", StandardCharsets.UTF_8);
        manager.tick();
        assertEquals(1L, manager.status(DamageScriptPhase.SETTLEMENT).revision());

        manager.reload();
        assertEquals(2L, manager.status(DamageScriptPhase.SETTLEMENT).revision());
        assertEquals(11.0D, manager.evaluate(Map.of(), Map.of()).finalDamage(), 1.0E-9);
    }

    @Test
    void runtimeFailureIsRecordedForStatus() throws Exception {
        DamageScriptManager manager = configured(true);
        manager.recordRuntimeFailure(DamageScriptPhase.SETTLEMENT,
                new DamageScriptException("测试错误", 2, 3));
        assertTrue(manager.status(DamageScriptPhase.SETTLEMENT).lastRuntimeError().contains("第 2 行第 3 列"));
    }
}
