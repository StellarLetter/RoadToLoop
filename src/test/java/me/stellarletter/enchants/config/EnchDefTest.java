package me.stellarletter.enchants.config;

import me.stellarletter.enchants.ModInfo;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnchDefTest {
    @TempDir
    Path dir;

    @Test
    void missingFileWritesDefaultsAndExposesSpecialProtection() throws Exception {
        Path file = dir.resolve("ench_def.json");
        EnchDef.load(file);

        assertTrue(Files.exists(file));
        EnchDef.Def special = EnchDef.get(ModInfo.id("special_protection"));
        assertNotNull(special);
        assertEquals(5, special.weight());
        assertEquals(0.95D, special.cap(), 1.0E-9);
        assertEquals(3, special.levels().size());
        assertEquals(0.5D, special.levels().get(0).chance(), 1.0E-9);
        assertEquals(0.05D, special.valueForLevel(1), 1.0E-9);
        assertEquals(0.15D, special.valueForLevel(3), 1.0E-9);

        EnchDef.Def expansion = EnchDef.get(ModInfo.id("expansion"));
        assertNotNull(expansion);
        assertTrue(expansion.levels().isEmpty());
    }

    @Test
    void invalidAndForeignEntriesAreHandled() throws Exception {
        Path file = dir.resolve("ench_def.json");
        Files.writeString(file, """
                {
                  "roadtoloop:special_protection": {
                    "weight": 7,
                    "cap": 1.5,
                    "levels": [
                      {"level": 2, "chance": 0.25, "value": 2.0},
                      {"level": 1, "chance": -1, "value": 0.05}
                    ]
                  },
                  "minecraft:protection": {"weight": 99},
                  "bad id": {"weight": 1}
                }
                """, StandardCharsets.UTF_8);
        EnchDef.load(file);

        EnchDef.Def special = EnchDef.get(ModInfo.id("special_protection"));
        assertNotNull(special);
        assertEquals(7, special.weight());
        assertEquals(1.0D, special.cap(), 1.0E-9);
        assertEquals(2, special.levels().size());
        assertEquals(1, special.levels().get(0).level());
        assertEquals(0.0D, special.levels().get(0).chance(), 1.0E-9);
        assertEquals(1.0D, special.valueForLevel(2), 1.0E-9);
        assertNull(EnchDef.get(Identifier.withDefaultNamespace("protection")));
        assertNull(EnchDef.get(ModInfo.id("nonexistent")));
    }

    @Test
    void brokenJsonFallsBackToDefaults() throws Exception {
        Path file = dir.resolve("ench_def.json");
        Files.writeString(file, "{not json", StandardCharsets.UTF_8);
        EnchDef.load(file);

        EnchDef.Def special = EnchDef.get(ModInfo.id("special_protection"));
        assertNotNull(special);
        assertEquals(3, special.levels().size());
        assertEquals(0.95D, special.cap(), 1.0E-9);
    }
}
