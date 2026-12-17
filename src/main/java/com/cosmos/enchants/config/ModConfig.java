package com.cosmos.enchants.config;

import com.cosmos.enchants.ModInfo;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Simple properties-backed configuration. Values are read once at startup and by /cosmosench reload.
 */
public final class ModConfig {
    private static Path path;
    private static Properties properties = new Properties();

    /** Maximum probability at k = 15; actual p = min(1, k/15 * maxSpecialChance). */
    public static double maxSpecialChance = 1.0D;
    /** Enchantment slot that may receive a special offer. */
    public static int specialSlot = 2;
    /** Whether the special level is limited by k. */
    public static boolean specialLevelByK = true;

    /** Fixed points dropped as crimson XP when a player dies. */
    public static int fixedCrimsonDrop = 100;
    /** Debug multiplier for the "cost equals vanilla level cost" rule. */
    public static double crimsonCostMultiplier = 1.0D;
    /** Whether the extra crimson orbs drop when keepInventory is on. */
    public static boolean dropCrimsonOnKeepInventory = false;
    public static boolean scoreboardFallback = true;
    public static boolean debug = false;

    private ModConfig() {
    }

    public static void load() {
        path = FabricLoader.getInstance().getConfigDir().resolve("cosmosench.properties");
        properties.clear();
        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                properties.load(in);
            } catch (IOException e) {
                ModInfo.LOGGER.error("Failed to read config {}", path, e);
            }
        } else {
            save();
        }

        maxSpecialChance = readDouble("maxSpecialChance", maxSpecialChance);
        specialSlot = readInt("specialSlot", specialSlot);
        specialLevelByK = readBoolean("specialLevelByK", specialLevelByK);
        fixedCrimsonDrop = Math.max(0, readInt("fixedCrimsonDrop", fixedCrimsonDrop));
        crimsonCostMultiplier = readDouble("crimsonCostMultiplier", crimsonCostMultiplier);
        dropCrimsonOnKeepInventory = readBoolean("dropCrimsonOnKeepInventory", dropCrimsonOnKeepInventory);
        scoreboardFallback = readBoolean("scoreboardFallback", scoreboardFallback);
        debug = readBoolean("debug", debug);
    }

    public static void save() {
        properties.setProperty("maxSpecialChance", Double.toString(maxSpecialChance));
        properties.setProperty("specialSlot", Integer.toString(specialSlot));
        properties.setProperty("specialLevelByK", Boolean.toString(specialLevelByK));
        properties.setProperty("fixedCrimsonDrop", Integer.toString(fixedCrimsonDrop));
        properties.setProperty("crimsonCostMultiplier", Double.toString(crimsonCostMultiplier));
        properties.setProperty("dropCrimsonOnKeepInventory", Boolean.toString(dropCrimsonOnKeepInventory));
        properties.setProperty("scoreboardFallback", Boolean.toString(scoreboardFallback));
        properties.setProperty("debug", Boolean.toString(debug));
        try {
            if (path != null) {
                Files.createDirectories(path.getParent());
                try (OutputStream out = Files.newOutputStream(path)) {
                    properties.store(out, "cosmosench configuration");
                }
            }
        } catch (IOException e) {
            ModInfo.LOGGER.error("Failed to write config {}", path, e);
        }
    }

    private static double readDouble(String key, double def) {
        String value = properties.getProperty(key);
        if (value == null) return def;
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            ModInfo.LOGGER.warn("Invalid {} value '{}', using {}", key, value, def);
            return def;
        }
    }

    private static int readInt(String key, int def) {
        String value = properties.getProperty(key);
        if (value == null) return def;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            ModInfo.LOGGER.warn("Invalid {} value '{}', using {}", key, value, def);
            return def;
        }
    }

    private static boolean readBoolean(String key, boolean def) {
        String value = properties.getProperty(key);
        if (value == null) return def;
        return Boolean.parseBoolean(value.trim());
    }
}
