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
    void defaultScriptExplicitlyRewritesVanillaArmorProtectionAndAbsorption() throws Exception {
        String source = defaultScriptSource();
        List<String> sideEffects = new ArrayList<>();
        List<List<Object>> resistanceStats = new ArrayList<>();
        Map<String, DamageScriptFunction> helpers = Map.of(
                "hurt_armor", arguments -> {
                    sideEffects.add("armor:" + arguments.get(0));
                    return null;
                },
                "award_resistance_stats", arguments -> {
                    resistanceStats.add(List.copyOf(arguments));
                    return null;
                });

        Map<String, Object> target = new LinkedHashMap<>();
        target.put("armor_value", 10.0D);
        target.put("toughness_value", 4.0D);
        target.put("absorption", 5.0D);
        target.put("effects", List.of());
        target.put("armor_enchantments", List.of(
                Map.of("slot", "head", "id", "minecraft:protection", "level", 4.0D)));
        target.put("equipment", Map.of(
                "chest", Map.of("enchantments", List.of(
                        Map.of("id", "minecraft:protection", "level", 4.0D)))));

        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("raw_damage", 10.0D);
        variables.put("target", target);
        variables.put("source", baseSource());
        variables.put("world", Map.of());

        DamageScriptResult result = ENGINE.execute(ENGINE.compile(source), variables, helpers, message -> {
        });

        // 10 → 护甲 10/韧性 4：10 * (1 - clamp(10 - 10 / 3, 2, 20) / 25) = 7.333…；
        // Protection IV 提供 4 点附魔保护：7.333… * (1 - 4 / 25) = 6.16；吸收盾 5 → 扣血 1.16。
        assertEquals(1.16D, result.finalDamage(), 1.0E-9);
        assertEquals(5.0D, result.absorbedDamage(), 1.0E-9);
        assertEquals(List.of("armor:10.0"), sideEffects);
        assertTrue(resistanceStats.isEmpty());
    }

    @Test
    void defaultScriptReadsResistanceBreachAndFireProtectionFromRawData() throws Exception {
        List<List<Object>> resistanceStats = new ArrayList<>();
        Map<String, DamageScriptFunction> helpers = Map.of(
                "hurt_armor", arguments -> null,
                "award_resistance_stats", arguments -> {
                    resistanceStats.add(List.copyOf(arguments));
                    return null;
                });

        Map<String, Object> weapon = new LinkedHashMap<>();
        weapon.put("empty", false);
        weapon.put("enchantments", List.of(
                Map.of("id", "minecraft:breach", "level", 2.0D)));

        Map<String, Object> target = new LinkedHashMap<>();
        target.put("armor_value", 10.0D);
        target.put("toughness_value", 4.0D);
        target.put("absorption", 0.0D);
        target.put("effects", List.of(
                Map.of("id", "minecraft:resistance", "amplifier", 1.0D)));
        target.put("armor_enchantments", List.of());
        target.put("equipment", Map.of(
                "chest", Map.of("enchantments", List.of(
                        Map.of("id", "minecraft:fire_protection", "level", 2.0D)))));

        Map<String, Object> source = baseSource();
        source.put("is_fire", true);
        source.put("weapon", weapon);

        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("raw_damage", 10.0D);
        variables.put("target", target);
        variables.put("source", source);
        variables.put("world", Map.of());

        DamageScriptResult result = ENGINE.execute(
                ENGINE.compile(defaultScriptSource()), variables, helpers, message -> {
                });

        // Breach II 使护甲有效性 0.2666… - 0.30 → 0，抗性 II ×0.6，火焰保护 II 提供 4 点保护 ×0.84。
        assertEquals(5.04D, result.finalDamage(), 1.0E-9);
        assertEquals(0.0D, result.absorbedDamage(), 1.0E-9);
        assertEquals(List.of(List.of(10.0D, 6.0D)), resistanceStats);
    }

    @Test
    void defaultSettlementScriptUsesCustomBreachPercentages() throws Exception {
        Map<String, DamageScriptFunction> helpers = Map.of(
                "hurt_armor", arguments -> null,
                "award_resistance_stats", arguments -> null);
        double[] expected = {8.8D, 9.4D, 10.0D};
        for (int index = 0; index < 3; index++) {
            Map<String, Object> target = new LinkedHashMap<>();
            target.put("armor_value", 20.0D);
            target.put("toughness_value", 0.0D);
            target.put("absorption", 0.0D);
            target.put("effects", List.of());
            target.put("armor_enchantments", List.of());
            target.put("equipment", Map.of());
            Map<String, Object> source = baseSource();
            source.put("weapon", Map.of("empty", false, "enchantments", List.of(
                    Map.of("id", "minecraft:breach", "level", (double) (index + 5)))));
            Map<String, Object> variables = new LinkedHashMap<>();
            variables.put("raw_damage", 10.0D);
            variables.put("target", target);
            variables.put("source", source);
            variables.put("world", Map.of());
            DamageScriptResult result = ENGINE.execute(
                    ENGINE.compile(defaultScriptSource()), variables, helpers, message -> {
                    });
            assertEquals(expected[index], result.finalDamage(), 1.0E-9,
                    "breach " + (index + 5));
        }
    }

    @Test
    void defaultSettlementScriptKeepsCloudProtectionFiveAndSixValues() throws Exception {
        Map<String, DamageScriptFunction> helpers = Map.of(
                "hurt_armor", arguments -> null,
                "award_resistance_stats", arguments -> null);
        List<List<Map<String, Object>>> enchantSets = List.of(
                List.of(Map.of("id", "minecraft:protection", "level", 5.0D)),
                List.of(Map.of("id", "minecraft:protection", "level", 6.0D)),
                List.of(Map.of("id", "minecraft:protection", "level", 6.0D),
                        Map.of("id", "minecraft:protection", "level", 6.0D)));
        double[] expected = {75.0D, 50.0D, 14.5D};
        for (int index = 0; index < enchantSets.size(); index++) {
            Map<String, Object> target = new LinkedHashMap<>();
            target.put("armor_value", 0.0D);
            target.put("toughness_value", 0.0D);
            target.put("absorption", 0.0D);
            target.put("effects", List.of());
            target.put("armor_enchantments", enchantSets.get(index));
            target.put("equipment", Map.of());
            Map<String, Object> source = baseSource();
            source.put("bypasses_armor", true);
            Map<String, Object> variables = new LinkedHashMap<>();
            variables.put("raw_damage", 100.0D);
            variables.put("target", target);
            variables.put("source", source);
            variables.put("world", Map.of());
            DamageScriptResult result = ENGINE.execute(
                    ENGINE.compile(defaultScriptSource()), variables, helpers, message -> {
                    });
            assertEquals(expected[index], result.finalDamage(), 1.0E-9, "case " + index);
        }
    }

    @Test
    void defaultScriptSkipsArmorAndMagicWhenBypassed() throws Exception {
        List<String> calls = new ArrayList<>();
        Map<String, DamageScriptFunction> helpers = Map.of(
                "hurt_armor", arguments -> {
                    calls.add("armor");
                    return null;
                },
                "award_resistance_stats", arguments -> {
                    calls.add("stats");
                    return null;
                });

        Map<String, Object> target = new LinkedHashMap<>();
        target.put("armor_value", 20.0D);
        target.put("toughness_value", 0.0D);
        target.put("absorption", 2.0D);
        target.put("effects", List.of(
                Map.of("id", "minecraft:resistance", "amplifier", 4.0D)));
        target.put("armor_enchantments", List.of(
                Map.of("slot", "head", "id", "minecraft:protection", "level", 4.0D)));
        target.put("equipment", Map.of(
                "chest", Map.of("enchantments", List.of(
                        Map.of("id", "minecraft:protection", "level", 4.0D)))));

        Map<String, Object> source = baseSource();
        source.put("bypasses_armor", true);
        source.put("bypasses_effects", true);
        source.put("bypasses_resistance", true);
        source.put("bypasses_enchantments", true);

        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("raw_damage", 7.0D);
        variables.put("target", target);
        variables.put("source", source);
        variables.put("world", Map.of());

        DamageScriptResult result = ENGINE.execute(
                ENGINE.compile(defaultScriptSource()), variables, helpers, message -> {
                });

        assertEquals(5.0D, result.finalDamage(), 1.0E-9);
        assertEquals(2.0D, result.absorbedDamage(), 1.0E-9);
        assertTrue(calls.isEmpty());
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
    void defaultProductionScriptRewritesVanillaAttackFormulas() throws Exception {
        String source = defaultProductionScriptSource();
        Map<String, DamageScriptFunction> helpers = Map.of(
                "enchant_damage", arguments -> (Double) arguments.get(0) + 2.0D,
                "item_attack_bonus", arguments -> 1.0D);
        Map<String, DamageScriptFunction> noWeaponHelpers = Map.of(
                "enchant_damage", arguments -> (Double) arguments.get(0),
                "item_attack_bonus", arguments -> 0.0D);

        assertEquals(8.5D, production(source, productionVariables(
                attack("player_melee", 10.0D, "attack_strength_scale", 0.5D, "critical", true), 7.0D),
                helpers, Map.of("empty", false)), 1.0E-9);
        assertEquals(4.8D, production(source, productionVariables(
                attack("player_sweep", 6.0D, "attack_strength_scale", 0.8D), 7.0D),
                helpers, Map.of("empty", false)), 1.0E-9);
        assertEquals(5.0D, production(source, productionVariables(
                attack("player_stab", 10.0D, "attack_strength_scale", 0.5D, "cooldown_applied", true), 7.0D),
                helpers, Map.of("empty", false)), 1.0E-9);
        assertEquals(12.0D, production(source, productionVariables(
                attack("player_stab", 10.0D, "attack_strength_scale", 0.5D, "cooldown_applied", false), 7.0D),
                helpers, Map.of("empty", false)), 1.0E-9);
        assertEquals(12.0D, production(source, productionVariables(
                attack("stab", 10.0D), 7.0D), helpers, Map.of("empty", false)), 1.0E-9);
        assertEquals(13.0D, production(source, productionVariables(
                attack("mob_melee", 10.0D), 7.0D), helpers, Map.of("empty", false)), 1.0E-9);
        assertEquals(8.0D, production(source, productionVariables(
                attack("arrow", 2.0D, "projectile_speed", 1.5D, "crit_arrow", true, "crit_bonus", 2.0D), 6.0D),
                helpers, Map.of("empty", false)), 1.0E-9);
        assertEquals(3.0D, production(source, productionVariables(
                attack("arrow", 2.0D, "projectile_speed", 1.5D, "crit_arrow", false, "crit_bonus", 0.0D), 3.0D),
                noWeaponHelpers, null), 1.0E-9);
        assertEquals(10.0D, production(source, productionVariables(
                attack("mob_melee", 10.0D), 10.0D), noWeaponHelpers, null), 1.0E-9);
        assertEquals(10.0D, production(source, productionVariables(
                attack("trident", 8.0D), 8.0D), helpers, Map.of("empty", false)), 1.0E-9);
        assertEquals(7.5D, production(source, productionVariables(
                attack("other", 7.5D), 7.5D), helpers, null), 1.0E-9);
    }

    @Test
    void defaultProductionScriptUsesCustomSmiteLevels() throws Exception {
        String source = defaultProductionScriptSource();
        for (int level = 6; level <= 7; level++) {
            double expectedBonus = level == 6 ? 25.0D : 50.0D;
            final int enchantLevel = level;
            Map<String, Object> weapon = weapon("minecraft:sword",
                    Map.of("id", "minecraft:smite", "level", (double) level));
            Map<String, DamageScriptFunction> helpers = Map.of(
                    "enchant_damage", arguments -> (Double) arguments.get(0) + 2.5D * enchantLevel,
                    "item_attack_bonus", arguments -> 0.0D);
            Map<String, Object> variables = productionVariables(
                    attack("player_melee", 10.0D, "attack_strength_scale", 1.0D, "critical", false),
                    7.0D, Map.of("type_tags", List.of("minecraft:sensitive_to_smite")), null);
            assertEquals(10.0D + expectedBonus,
                    production(source, variables, helpers, weapon), 1.0E-9);
        }
    }

    @Test
    void defaultProductionScriptUsesCustomDensityLevels() throws Exception {
        String source = defaultProductionScriptSource();
        for (int level = 6; level <= 7; level++) {
            double expected = level == 6 ? 60.0D : 115.0D;
            Map<String, Object> weapon = weapon("minecraft:mace",
                    Map.of("id", "minecraft:density", "level", (double) level));
            Map<String, Object> entity = new LinkedHashMap<>();
            entity.put("attributes", Map.of("minecraft:sweeping_damage_ratio", 0.5D));
            entity.put("fall_distance", 10.0D);
            entity.put("fall_flying", false);
            Map<String, Object> sourceMap = new LinkedHashMap<>();
            sourceMap.put("entity", entity);
            Map<String, DamageScriptFunction> helpers = Map.of(
                    "enchant_damage", arguments -> (Double) arguments.get(0),
                    "item_attack_bonus", arguments -> 0.0D);
            Map<String, Object> variables = productionVariables(
                    attack("player_melee", 10.0D, "attack_strength_scale", 1.0D, "critical", false),
                    7.0D, Map.of(), sourceMap);
            assertEquals(expected, production(source, variables, helpers, weapon), 1.0E-9);
        }
    }

    @Test
    void defaultProductionScriptUsesCustomSweepingEdgeLevels() throws Exception {
        String source = defaultProductionScriptSource();
        Map<String, DamageScriptFunction> helpers = Map.of(
                "enchant_damage", arguments -> (Double) arguments.get(0),
                "item_attack_bonus", arguments -> 0.0D);
        for (int level = 4; level <= 5; level++) {
            double expected = level == 4 ? 13.5D : 21.0D;
            Map<String, Object> weapon = weapon("minecraft:iron_sword",
                    Map.of("id", "minecraft:sweeping_edge", "level", (double) level));
            Map<String, Object> variables = productionVariables(
                    attack("player_sweep", 10.0D, "attack_strength_scale", 1.0D), 7.0D);
            assertEquals(expected, production(source, variables, helpers, weapon), 1.0E-9);
        }
    }

    @Test
    void defaultProductionScriptUsesCustomPowerLevelsAndLockedBase() throws Exception {
        String source = defaultProductionScriptSource();
        for (int level = 6; level <= 9; level++) {
            double vanillaBonus = 0.5D * level + 0.5D;
            double factor = switch (level) {
                case 6 -> 3.5D;
                case 7 -> 6.5D;
                case 8 -> 12.0D;
                default -> 23.0D;
            };
            double expectedNoPower = level == 6 ? 10.0D : 8.0D;
            Map<String, Object> weapon = weapon("minecraft:bow",
                    Map.of("id", "minecraft:power", "level", (double) level));
            Map<String, DamageScriptFunction> helpers = Map.of(
                    "enchant_damage", arguments -> (Double) arguments.get(0) + vanillaBonus,
                    "item_attack_bonus", arguments -> 0.0D);
            Map<String, Object> variables = productionVariables(
                    attack("arrow", 2.0D - vanillaBonus, "projectile_speed", 3.0D,
                            "crit_arrow", true, "crit_bonus", 4.0D),
                    6.0D);
            assertEquals(expectedNoPower * factor,
                    production(source, variables, helpers, weapon), 1.0E-9, "power " + level);
        }
    }

    @Test
    void productionScriptRequiresValidProducedDamage() {
        DamageScriptException missing = assertThrows(DamageScriptException.class,
                () -> production("final_damage = 1\n", Map.of(), Map.of(), null));
        assertTrue(missing.getMessage().contains("produced_damage"), missing.getMessage());

        DamageScriptException negative = assertThrows(DamageScriptException.class,
                () -> production("produced_damage = -1\n", Map.of(), Map.of(), null));
        assertTrue(negative.getMessage().contains("produced_damage"), negative.getMessage());

        DamageScriptException notNumber = assertThrows(DamageScriptException.class,
                () -> production("produced_damage = \"3\"\n", Map.of(), Map.of(), null));
        assertTrue(notNumber.getMessage().contains("produced_damage"), notNumber.getMessage());
    }

    @Test
    void productionScriptCanComputeFormulaFromAttackerSnapshot() throws Exception {
        String source = """
                produced_damage = source.entity.attributes["minecraft:attack_damage"] * attack.attack_strength_scale
                """;
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("raw_damage", 1.0D);
        variables.put("source", Map.of("entity", Map.of("attributes", Map.of("minecraft:attack_damage", 12.0D))));
        variables.put("attack", attack("player_melee", 12.0D, "attack_strength_scale", 0.25D));
        assertEquals(3.0D, production(source, variables, Map.of(), null), 1.0E-9);
    }

    @Test
    void syntaxErrorFromCompileHasPosition() {
        DamageScriptException error = assertThrows(DamageScriptException.class,
                () -> ENGINE.compile("x = [1, 2\ny = 3\n"));
        assertTrue(error.line() > 0, error.describe());
    }

    private static Map<String, Object> baseSource() {
        Map<String, Object> source = new LinkedHashMap<>();
        source.put("tags", List.of());
        source.put("bypasses_armor", false);
        source.put("bypasses_effects", false);
        source.put("bypasses_resistance", false);
        source.put("bypasses_enchantments", false);
        source.put("bypasses_invulnerability", false);
        source.put("is_fire", false);
        source.put("is_projectile", false);
        source.put("is_explosion", false);
        source.put("is_fall", false);
        source.put("weapon", null);
        return source;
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

    static String defaultProductionScriptSource() throws Exception {
        try (InputStream in = DamageScriptEngineTest.class.getResourceAsStream(
                "/roadtoloop/damage-production-script-default.script")) {
            assertNotNull(in, "默认伤害产生脚本资源不存在");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Map<String, Object> attack(String kind, double baseDamage, Object... extra) {
        Map<String, Object> attack = new LinkedHashMap<>();
        attack.put("kind", kind);
        attack.put("base_damage", baseDamage);
        for (int i = 0; i + 1 < extra.length; i += 2) {
            attack.put((String) extra[i], extra[i + 1]);
        }
        return attack;
    }

    private static Map<String, Object> productionVariables(Map<String, Object> attack, double rawDamage) {
        return productionVariables(attack, rawDamage, Map.of(), null);
    }

    private static Map<String, Object> productionVariables(
            Map<String, Object> attack,
            double rawDamage,
            Map<String, Object> target,
            Map<String, Object> source) {
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("raw_damage", rawDamage);
        variables.put("target", target == null ? Map.of() : target);
        variables.put("source", source == null
                ? Map.of("entity", Map.of(
                "attributes", Map.of("minecraft:sweeping_damage_ratio", 0.5D)))
                : source);
        variables.put("world", Map.of());
        variables.put("attack", attack);
        return variables;
    }

    private static Map<String, Object> weapon(String id, Map<String, Object> enchantment) {
        Map<String, Object> weapon = new LinkedHashMap<>();
        weapon.put("empty", false);
        weapon.put("id", id);
        weapon.put("enchantments", List.of(enchantment));
        return weapon;
    }

    private static double production(
            String source,
            Map<String, Object> variables,
            Map<String, DamageScriptFunction> functions,
            Map<String, Object> weapon) throws DamageScriptException {
        Map<String, Object> withWeapon = new LinkedHashMap<>(variables);
        withWeapon.put("weapon", weapon);
        return ENGINE.executeProduction(ENGINE.compile(source), withWeapon, functions, message -> {
        });
    }
}
