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
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageScriptManagerTest {
    @TempDir
    Path configDir;

    @Test
    void generatesDefaultScriptOnFirstConfigure() throws Exception {
        DamageScriptManager manager = new DamageScriptManager();
        manager.configure(configDir, true, "roadtoloop-damage.script", true);

        Path script = configDir.resolve("roadtoloop-damage.script");
        assertTrue(Files.exists(script));
        assertTrue(Files.readString(script, StandardCharsets.UTF_8).contains("final_damage"));
        DamageScriptStatus status = manager.status();
        assertTrue(status.enabled());
        assertTrue(status.loaded());
        assertEquals(1L, status.revision());
        assertNull(status.lastError());
        assertNull(status.lastRuntimeError());
    }

    @Test
    void tickHotReloadsChangedContentAndKeepsLastGoodOnError() throws Exception {
        DamageScriptManager manager = new DamageScriptManager();
        manager.configure(configDir, true, "roadtoloop-damage.script", true);
        Path script = configDir.resolve("roadtoloop-damage.script");

        Files.writeString(script, "final_damage = 7\n", StandardCharsets.UTF_8);
        manager.tick();
        DamageScriptStatus reloaded = manager.status();
        assertEquals(2L, reloaded.revision());
        assertEquals(7.0D, manager.evaluate(Map.of(), Map.of()).finalDamage(), 1.0E-9);

        Files.writeString(script, "this is not valid\n", StandardCharsets.UTF_8);
        manager.tick();
        DamageScriptStatus failed = manager.status();
        assertEquals(2L, failed.revision());
        assertNotNull(failed.lastError());
        assertEquals(7.0D, manager.evaluate(Map.of(), Map.of()).finalDamage(), 1.0E-9);
    }

    @Test
    void missingFileAfterLoadKeepsLastValidScript() throws Exception {
        DamageScriptManager manager = new DamageScriptManager();
        manager.configure(configDir, true, "roadtoloop-damage.script", true);
        Path script = configDir.resolve("roadtoloop-damage.script");
        Files.writeString(script, "final_damage = 3\n", StandardCharsets.UTF_8);
        manager.tick();

        Files.delete(script);
        manager.tick();
        DamageScriptStatus status = manager.status();
        assertTrue(status.fileMissing());
        assertTrue(status.loaded());
        assertEquals(3.0D, manager.evaluate(Map.of(), Map.of()).finalDamage(), 1.0E-9);

        manager.reload();
        DamageScriptStatus regenerated = manager.status();
        assertFalse(regenerated.fileMissing());
        assertTrue(Files.exists(script));
        assertNull(regenerated.lastError());
    }

    @Test
    void hotReloadCanBeDisabled() throws Exception {
        DamageScriptManager manager = new DamageScriptManager();
        manager.configure(configDir, true, "roadtoloop-damage.script", false);
        Path script = configDir.resolve("roadtoloop-damage.script");

        Files.writeString(script, "final_damage = 11\n", StandardCharsets.UTF_8);
        manager.tick();
        assertEquals(1L, manager.status().revision());

        manager.reload();
        assertEquals(2L, manager.status().revision());
        assertEquals(11.0D, manager.evaluate(Map.of(), Map.of()).finalDamage(), 1.0E-9);
    }

    @Test
    void runtimeFailureIsRecordedForStatus() throws Exception {
        DamageScriptManager manager = new DamageScriptManager();
        manager.configure(configDir, true, "roadtoloop-damage.script", true);
        manager.recordRuntimeFailure(new DamageScriptException("测试错误", 2, 3));
        assertTrue(manager.status().lastRuntimeError().contains("第 2 行第 3 列"));
    }
}
