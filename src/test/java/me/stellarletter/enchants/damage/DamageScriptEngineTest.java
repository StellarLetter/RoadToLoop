package me.stellarletter.enchants.damage;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamageScriptEngineTest {
    private static final DamageScriptEngine ENGINE = new DamageScriptEngine();

    @Test
    void defaultScriptMatchesVanillaSettlement() throws Exception {
        String source = defaultScriptSource();
        List<String> calls = new ArrayList<>();
        Map<String, DamageScriptFunction> helpers = Map.of(
                "vanilla_armor", arguments -> {
                    calls.add("armor");
                    return (Double) arguments.get(0) * 0.8D;
                },
                "vanilla_magic", arguments -> {
                    calls.add("magic");
                    return (Double) arguments.get(0) * 0.7D;
                });

        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("raw_damage", 10.0D);
        variables.put("target", Map.of("absorption", 5.0D));
        variables.put("source", Map.of());
        variables.put("world", Map.of());

        DamageScriptResult result = ENGINE.execute(ENGINE.compile(source), variables, helpers, message -> {
        });

        assertEquals(List.of("armor", "magic"), calls);
        assertEquals(0.6D, result.finalDamage(), 1.0E-9);
        assertEquals(5.0D, result.absorbedDamage(), 1.0E-9);
    }

    @Test
    void pythonStyleControlFlowCollectionsAndFunctionsWork() throws Exception {
        String source = """
                total = 0
                for i in range(1, 5):
                    if i % 2 == 0:
                        total += i
                    else:
                        total += 1
                values = [1, 2, 3]
                d = {"a": 1, "b": 2}
                length = len(values)
                while length > 0:
                    length -= 1
                    if length == 1:
                        continue
                    if length == 0:
                        break
                final_damage = total + d["a"] + values[-1] + (1 if total > 0 else 0)
                absorbed_damage = clamp(9, 0, 5)
                """;

        DamageScriptResult result = execute(source, Map.of(), Map.of());
        assertEquals(13.0D, result.finalDamage(), 1.0E-9);
        assertEquals(5.0D, result.absorbedDamage(), 1.0E-9);
    }

    @Test
    void rawArmorEnchantmentsAreAvailableToScripts() throws Exception {
        String source = """
                total = 0
                for ench in target.armor_enchantments:
                    if ench.id == "minecraft:protection":
                        total += ench.level
                final_damage = total
                """;
        Map<String, Object> target = Map.of("armor_enchantments", List.of(
                Map.of("slot", "head", "id", "minecraft:protection", "level", 4.0D),
                Map.of("slot", "chest", "id", "minecraft:protection", "level", 2.0D),
                Map.of("slot", "legs", "id", "minecraft:unbreaking", "level", 3.0D)));

        DamageScriptResult result = execute(source, Map.of("target", target), Map.of());
        assertEquals(6.0D, result.finalDamage(), 1.0E-9);
    }

    @Test
    void chainedComparisonMembershipAndLogicalAndReturnOperands() throws Exception {
        String source = """
                allowed = 0 < 2 < 3 and "minecraft:is_fire" in source.tags
                value = None or 4
                final_damage = value if allowed else 99
                """;
        Map<String, Object> sourceMap = Map.of("tags", List.of("minecraft:is_fire", "minecraft:bypasses_armor"));
        DamageScriptResult result = execute(source, Map.of("source", sourceMap), Map.of());
        assertEquals(4.0D, result.finalDamage(), 1.0E-9);
    }

    @Test
    void syntaxErrorReportsLineAndColumn() {
        DamageScriptException error = assertThrows(DamageScriptException.class,
                () -> ENGINE.compile("final_damage = 1\nif True\n    final_damage = 2\n"));
        assertEquals(2, error.line());
        assertTrue(error.describe().contains("第 2 行"), error.describe());
    }

    @Test
    void elifAndElseBranchesWork() throws Exception {
        String source = """
                value = 0
                if False:
                    value = 1
                elif True:
                    value = 2
                else:
                    value = 3
                final_damage = value
                """;
        DamageScriptResult result = execute(source, Map.of(), Map.of());
        assertEquals(2.0D, result.finalDamage(), 1.0E-9);
    }

    @Test
    void powerFloorDivisionModuloAndNotInFollowPythonStyle() throws Exception {
        String source = """
                value = 2 ** 3 ** 2
                final_damage = value // 5 + (-3) % 4 + (5 if 1 not in [2, 3] else 0)
                """;
        DamageScriptResult result = execute(source, Map.of(), Map.of());
        assertEquals(108.0D, result.finalDamage(), 1.0E-9);
    }

    @Test
    void missingFinalDamageIsRejected() {
        DamageScriptException error = assertThrows(DamageScriptException.class,
                () -> execute("absorbed_damage = 1\n", Map.of(), Map.of()));
        assertTrue(error.getMessage().contains("final_damage"), error.getMessage());
    }

    @Test
    void infiniteLoopIsStoppedByStepLimit() throws Exception {
        DamageScriptEngine limited = new DamageScriptEngine(50);
        DamageScriptException error = assertThrows(DamageScriptException.class,
                () -> limited.execute(limited.compile("while True:\n    pass\nfinal_damage = 1\n"),
                        Map.of(), Map.of(), message -> {
                        }));
        assertTrue(error.getMessage().contains("步数"), error.getMessage());
    }

    @Test
    void syntaxErrorFromCompileHasPosition() {
        DamageScriptException error = assertThrows(DamageScriptException.class,
                () -> ENGINE.compile("x = [1, 2\ny = 3\n"));
        assertTrue(error.line() > 0, error.describe());
    }

    private static DamageScriptResult execute(
            String source, Map<String, Object> variables, Map<String, DamageScriptFunction> functions)
            throws DamageScriptException {
        return ENGINE.execute(ENGINE.compile(source), variables, functions, message -> {
        });
    }

    static String defaultScriptSource() throws Exception {
        try (InputStream in = DamageScriptEngineTest.class.getResourceAsStream(
                "/roadtoloop/damage-script-default.script")) {
            assertNotNull(in, "默认伤害脚本资源不存在");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
