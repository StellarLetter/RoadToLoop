package me.stellarletter.enchants.paper;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 伤害类型标签的回归护栏：代价的绝对伤害（灼烧、孤独诅咒）必须仍然不产生击退，
 * 且不能因此丢掉原有的 bypass 语义。
 */
class DamageTypeTagsTest {
    @Test
    void absoluteDamageNeverKnocksBack() {
        assertTrue(RegistryBootstrap.ABSOLUTE_DAMAGE_TAGS.contains("no_knockback"));
    }

    @Test
    void absoluteDamageStillBypassesEveryVanillaReduction() {
        assertTrue(RegistryBootstrap.ABSOLUTE_DAMAGE_TAGS.containsAll(java.util.List.of(
                "bypasses_armor", "bypasses_cooldown", "bypasses_effects",
                "bypasses_enchantments", "bypasses_invulnerability", "bypasses_resistance")));
    }

    @Test
    void ascendedFireDamageNeverKnocksBack() {
        assertTrue(RegistryBootstrap.FIRE_DAMAGE_TAGS.contains("no_knockback"));
        assertTrue(RegistryBootstrap.FIRE_DAMAGE_TAGS.contains("bypasses_armor"));
        assertTrue(RegistryBootstrap.FIRE_DAMAGE_TAGS.contains("bypasses_cooldown"));
    }

    @Test
    void ascendedFireDamageKeepsCreativeImmunity() {
        // 火焰附加的持续燃烧不绕过无敌：创造模式本就免疫，别把 bypasses_invulnerability 加进来。
        assertFalse(RegistryBootstrap.FIRE_DAMAGE_TAGS.contains("bypasses_invulnerability"));
    }
}
