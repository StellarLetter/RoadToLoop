package me.stellarletter.enchants.config;

import me.stellarletter.enchants.ModInfo;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Simple properties-backed configuration. Values are read once at startup and by /roadtoloop reload.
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

    /** Whether the extra crimson orbs drop when keepInventory is on. */
    public static boolean dropCrimsonOnKeepInventory = false;
    public static boolean scoreboardFallback = true;
    /** 念力药水增加的方块 / 实体触及距离（格）。 */
    public static double reachBonusBlock = 2.0D;
    public static double reachBonusEntity = 2.0D;
    /** 危险药水：每个区块额外增加的自然刷怪尝试次数。 */
    public static int dangerExtraSpawnAttempts = 2;
    /** 和平药水：刷怪尝试被跳过的概率（0~1）。 */
    public static double peaceSpawnReduction = 0.75D;
    /** 没装模组的客户端用计分板显示自定义药水效果。 */
    public static boolean potionScoreboardFallback = true;
    public static boolean debug = false;

    /** 伊莱斯砧结构：下层底座 / 上层顶部的方块列表（逗号分隔，支持 #标签）。 */
    public static String eilesAnvilBaseBlocks = "#minecraft:anvil";
    public static String eilesAnvilTopBlocks = "minecraft:magma_block";
    /** 伊莱斯砧产出物品时附加的烙印等级。 */
    public static int eilesAnvilBrandLevel = 1;
    /** 伊莱斯砧产出物品时附加的灼热等级。 */
    public static int eilesAnvilScorchLevel = 1;

    private ModConfig() {
    }

    public static void load() {
        path = FabricLoader.getInstance().getConfigDir().resolve("roadtoloop.properties");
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
        eilesAnvilBaseBlocks = readString("eilesAnvilBaseBlocks", eilesAnvilBaseBlocks);
        eilesAnvilTopBlocks = readString("eilesAnvilTopBlocks", eilesAnvilTopBlocks);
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
        properties.setProperty("eilesAnvilBaseBlocks", eilesAnvilBaseBlocks);
        properties.setProperty("eilesAnvilTopBlocks", eilesAnvilTopBlocks);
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
