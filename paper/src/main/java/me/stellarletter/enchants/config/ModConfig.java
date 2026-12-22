package me.stellarletter.enchants.config;

import me.stellarletter.enchants.ModInfo;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Simple properties-backed configuration for the Paper plugin. Keys and defaults match the
 * Fabric version; files live in the plugin data folder ({@code plugins/RoadToLoop}).
 */
public final class ModConfig {
    private static Path directory = Path.of("config");
    private static Path path = directory.resolve("roadtoloop.properties");
    private static Properties properties = new Properties();

    /** Maximum probability at k = 15; actual p = min(1, k/15 * maxSpecialChance). */
    public static double maxSpecialChance = 1.0D;
    /** Enchantment slot that may receive a special offer. */
    public static int specialSlot = 2;
    /** Whether the special level is limited by k. */
    public static boolean specialLevelByK = true;

    /** Whether the extra crimson orbs drop when keepInventory is on. */
    public static boolean dropCrimsonOnKeepInventory = false;
    public static boolean scoreboardFallback = true;
    /** Reach potion bonus for block / entity interaction range (blocks). */
    public static double reachBonusBlock = 2.0D;
    public static double reachBonusEntity = 2.0D;
    /** Danger potion: extra natural spawn attempts per chunk. */
    public static int dangerExtraSpawnAttempts = 2;
    /** Peace potion: chance that a natural spawn attempt is skipped (0~1). */
    public static double peaceSpawnReduction = 0.75D;
    /** Scoreboard fallback for clients without the mod. */
    public static boolean potionScoreboardFallback = true;
    public static boolean debug = false;
    /** Custom damage settlement script switch. */
    public static boolean damageScriptEnabled = true;
    /** Settlement script file; relative paths use the config directory. */
    public static String damageScriptFile = "roadtoloop-damage.script";
    /** Custom damage production script switch. */
    public static boolean damageProductionScriptEnabled = true;
    /** Production script file; relative paths use the config directory. */
    public static String damageProductionScriptFile = "roadtoloop-damage-production.script";
    /** Whether the server polls the script files once per second. */
    public static boolean damageScriptHotReload = true;

    /** Eiles anvil structure: base block list (comma separated, supports #tags). */
    public static String eilesAnvilBaseBlocks = "#minecraft:anvil";
    /** Brand level applied to Eiles anvil output items. */
    public static int eilesAnvilBrandLevel = 1;
    /** Scorch level applied to Eiles anvil output items. */
    public static int eilesAnvilScorchLevel = 1;

    private ModConfig() {
    }

    public static Path directory() {
        return directory;
    }

    public static Path path() {
        return path;
    }

    /** Sets the directory holding the config file and the default script files. */
    public static void setDirectory(Path dir) {
        directory = dir;
        path = directory.resolve("roadtoloop.properties");
    }

    public static void load() {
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
        dropCrimsonOnKeepInventory = readBoolean("dropCrimsonOnKeepInventory", dropCrimsonOnKeepInventory);
        scoreboardFallback = readBoolean("scoreboardFallback", scoreboardFallback);
        reachBonusBlock = Math.max(0.0D, readDouble("reachBonusBlock", reachBonusBlock));
        reachBonusEntity = Math.max(0.0D, readDouble("reachBonusEntity", reachBonusEntity));
        dangerExtraSpawnAttempts = Math.max(0, readInt("dangerExtraSpawnAttempts", dangerExtraSpawnAttempts));
        peaceSpawnReduction = Math.clamp(readDouble("peaceSpawnReduction", peaceSpawnReduction), 0.0D, 1.0D);
        potionScoreboardFallback = readBoolean("potionScoreboardFallback", potionScoreboardFallback);
        debug = readBoolean("debug", debug);
        damageScriptEnabled = readBoolean("damageScriptEnabled", damageScriptEnabled);
        damageScriptFile = readString("damageScriptFile", damageScriptFile);
        if (damageScriptFile.isEmpty()) {
            damageScriptFile = "roadtoloop-damage.script";
        }
        damageProductionScriptEnabled = readBoolean("damageProductionScriptEnabled", damageProductionScriptEnabled);
        damageProductionScriptFile = readString("damageProductionScriptFile", damageProductionScriptFile);
        if (damageProductionScriptFile.isEmpty()) {
            damageProductionScriptFile = "roadtoloop-damage-production.script";
        }
        damageScriptHotReload = readBoolean("damageScriptHotReload", damageScriptHotReload);
        eilesAnvilBaseBlocks = readString("eilesAnvilBaseBlocks", eilesAnvilBaseBlocks);
        eilesAnvilBrandLevel = Math.clamp(readInt("eilesAnvilBrandLevel", eilesAnvilBrandLevel), 1, 255);
        eilesAnvilScorchLevel = Math.clamp(readInt("eilesAnvilScorchLevel", eilesAnvilScorchLevel), 1, 255);
    }

    public static void save() {
        properties.setProperty("maxSpecialChance", Double.toString(maxSpecialChance));
        properties.setProperty("specialSlot", Integer.toString(specialSlot));
        properties.setProperty("specialLevelByK", Boolean.toString(specialLevelByK));
        properties.setProperty("dropCrimsonOnKeepInventory", Boolean.toString(dropCrimsonOnKeepInventory));
        properties.setProperty("scoreboardFallback", Boolean.toString(scoreboardFallback));
        properties.setProperty("reachBonusBlock", Double.toString(reachBonusBlock));
        properties.setProperty("reachBonusEntity", Double.toString(reachBonusEntity));
        properties.setProperty("dangerExtraSpawnAttempts", Integer.toString(dangerExtraSpawnAttempts));
        properties.setProperty("peaceSpawnReduction", Double.toString(peaceSpawnReduction));
        properties.setProperty("potionScoreboardFallback", Boolean.toString(potionScoreboardFallback));
        properties.setProperty("debug", Boolean.toString(debug));
        properties.setProperty("damageScriptEnabled", Boolean.toString(damageScriptEnabled));
        properties.setProperty("damageScriptFile", damageScriptFile);
        properties.setProperty("damageProductionScriptEnabled", Boolean.toString(damageProductionScriptEnabled));
        properties.setProperty("damageProductionScriptFile", damageProductionScriptFile);
        properties.setProperty("damageScriptHotReload", Boolean.toString(damageScriptHotReload));
        properties.setProperty("eilesAnvilBaseBlocks", eilesAnvilBaseBlocks);
        properties.setProperty("eilesAnvilBrandLevel", Integer.toString(eilesAnvilBrandLevel));
        properties.setProperty("eilesAnvilScorchLevel", Integer.toString(eilesAnvilScorchLevel));
        try {
            if (path != null) {
                Files.createDirectories(path.getParent());
                try (OutputStream out = Files.newOutputStream(path)) {
                    properties.store(out, "roadtoloop configuration");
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

    private static String readString(String key, String def) {
        String value = properties.getProperty(key);
        return value == null ? def : value.trim();
    }
}
