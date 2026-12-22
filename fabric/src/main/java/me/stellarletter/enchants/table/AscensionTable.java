package me.stellarletter.enchants.table;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Vanilla enchantments that can receive levels above their vanilla maximum through special offers.
 * Max levels come from the handwritten design sheet. The protection series was later lowered to VI
 * by the user (V and VI are offered, VII is not); Breach and Piercing still reach VII.
 */
public final class AscensionTable {
    private static final Map<ResourceKey<Enchantment>, Integer> TARGETS;
    public static final String[] CUSTOM_ENCHANTMENTS = {"expansion", "homing", "rally"};

    static {
        Map<ResourceKey<Enchantment>, Integer> map = new LinkedHashMap<>();
        // A: IV -> VI for the protection series (V-VI); Breach and Piercing still go IV -> VII.
        put(map, "blast_protection", 6);
        put(map, "projectile_protection", 6);
        put(map, "protection", 6);
        put(map, "feather_falling", 6);
        put(map, "breach", 7);
        put(map, "piercing", 7);
        // B: II -> V
        put(map, "fire_aspect", 5);
        put(map, "punch", 5);
        put(map, "knockback", 5);
        // C: III -> V
        put(map, "looting", 5);
        put(map, "lunge", 5);
        put(map, "quick_charge", 5);
        put(map, "riptide", 5);
        put(map, "unbreaking", 5);
        put(map, "sweeping_edge", 5);
        // D: V -> VII
        put(map, "density", 7);
        put(map, "efficiency", 7);
        put(map, "smite", 7);
        // E: V -> IX
        put(map, "sharpness", 9);
        put(map, "power", 9);
        // F: I -> III
        put(map, "multishot", 3);
        put(map, "flame", 3);
        TARGETS = Collections.unmodifiableMap(map);
    }

    private AscensionTable() {
    }

    private static void put(Map<ResourceKey<Enchantment>, Integer> map, String path, int maxLevel) {
        map.put(ResourceKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace(path)), maxLevel);
    }

    public static Map<ResourceKey<Enchantment>, Integer> targets() {
        return TARGETS;
    }

    public static Integer targetMax(ResourceKey<Enchantment> key) {
        return TARGETS.get(key);
    }

    /**
     * Whether a vanilla ascension target may be offered on this stack. Axes only accept ascension
     * targets that are primary items for them (efficiency, unbreaking): vanilla weapon
     * enchantments such as sharpness and smite also accept axes through #minecraft:enchantable/weapon
     * but are not primary items for axes, so they stay out of the axe ascension pool.
     */
    public static boolean supportsAscension(Holder<Enchantment> enchantment, ItemStack stack) {
        Enchantment value = enchantment.value();
        return supportsAscension(stack.is(ItemTags.AXES), value.canEnchant(stack), value.isPrimaryItem(stack));
    }

    /**
     * Testable core of {@link #supportsAscension}; tag/vanilla checks are passed in by the caller.
     */
    static boolean supportsAscension(boolean isAxe, boolean canEnchant, boolean isPrimaryItem) {
        return canEnchant && (!isAxe || isPrimaryItem);
    }
}
