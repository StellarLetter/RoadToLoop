package me.stellarletter.enchants.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.stellarletter.enchants.ModInfo;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Definitions for this mod's own custom special enchantments
 * ({@code config/roadtoloop/ench_def.json}).
 *
 * <p>Each entry controls the enchantment's special-offer weight and, optionally, a per-level chance table.
 * {@code value} is the protection-layer reduction granted by that level of {@code roadtoloop:special_protection};
 * {@code cap} (on that same entry) is the post-breakthrough cap of the protection layer. Vanilla ascension
 * enchantments are still defined by {@link me.stellarletter.enchants.table.AscensionTable}; the global
 * special-offer trigger chance is still {@link ModConfig#maxSpecialChance}.</p>
 */
public final class EnchDef {
    public static final Identifier SPECIAL_PROTECTION = ModInfo.id("special_protection");

    private static final double DEFAULT_CAP = 0.95D;
    private static final double MIN_CAP = 0.8D;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** One level of a custom special enchantment. {@code chance} is relative to the other levels of the same entry. */
    public record LevelDef(int level, double chance, double value) {
    }

    /** A custom special enchantment definition. {@code cap} is only used by special protection. */
    public record Def(Identifier id, int weight, double cap, List<LevelDef> levels) {
        public boolean hasLevels() {
            return !levels.isEmpty();
        }

        /** Whether at least one level can be selected by the offer's level roll. */
        public boolean hasSelectableLevel() {
            for (LevelDef level : levels) {
                if (level.chance() > 0.0D) {
                    return true;
                }
            }
            return false;
        }

        public double valueForLevel(int level) {
            for (LevelDef entry : levels) {
                if (entry.level() == level) {
                    return entry.value();
                }
            }
            return 0.0D;
        }
    }

    private static Map<Identifier, Def> defs = defaults();

    private EnchDef() {
    }

    public static void load() {
        load(FabricLoader.getInstance().getConfigDir().resolve("roadtoloop").resolve("ench_def.json"));
    }

    /** Package-private for tests; the runtime always uses the config directory form above. */
    static void load(Path file) {
        Map<Identifier, Def> loaded = null;
        if (Files.exists(file)) {
            try {
                String text = Files.readString(file, StandardCharsets.UTF_8);
                loaded = parse(JsonParser.parseString(text));
            } catch (Exception e) {
                ModInfo.LOGGER.error("Failed to read {}; using built-in defaults", file, e);
            }
        } else {
            try {
                writeDefaults(file);
            } catch (IOException e) {
                ModInfo.LOGGER.error("Failed to write default {}", file, e);
            }
        }
        defs = loaded != null ? Collections.unmodifiableMap(loaded) : defaults();
    }

    public static Map<Identifier, Def> custom() {
        return defs;
    }

    public static Def get(Identifier id) {
        return defs.get(id);
    }

    /** The protection-layer reduction granted by one piece at this level. */
    public static double specialProtectionValue(int level) {
        Def def = defs.get(SPECIAL_PROTECTION);
        return def == null ? 0.0D : def.valueForLevel(level);
    }

    /** The protection-layer cap while the target has special protection. */
    public static double specialProtectionCap() {
        Def def = defs.get(SPECIAL_PROTECTION);
        return def == null ? DEFAULT_CAP : def.cap();
    }

    private static Map<Identifier, Def> defaults() {
        Map<Identifier, Def> map = new LinkedHashMap<>();
        for (String path : List.of("expansion", "homing", "rally")) {
            Identifier id = ModInfo.id(path);
            map.put(id, new Def(id, 2, 1.0D, List.of()));
        }
        map.put(SPECIAL_PROTECTION, new Def(SPECIAL_PROTECTION, 5, DEFAULT_CAP, List.of(
                new LevelDef(1, 0.5D, 0.05D),
                new LevelDef(2, 0.3D, 0.10D),
                new LevelDef(3, 0.2D, 0.15D)
        )));
        return Collections.unmodifiableMap(map);
    }

    private static void writeDefaults(Path file) throws IOException {
        JsonObject root = new JsonObject();
        for (Def def : defaults().values()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("weight", def.weight());
            if (!def.levels().isEmpty()) {
                boolean specialProtection = def.id().equals(SPECIAL_PROTECTION);
                if (specialProtection) {
                    entry.addProperty("cap", def.cap());
                }
                JsonArray levels = new JsonArray();
                for (LevelDef level : def.levels()) {
                    JsonObject levelObject = new JsonObject();
                    levelObject.addProperty("level", level.level());
                    levelObject.addProperty("chance", level.chance());
                    if (specialProtection) {
                        levelObject.addProperty("value", level.value());
                    }
                    levels.add(levelObject);
                }
                entry.add("levels", levels);
            }
            root.add(def.id().toString(), entry);
        }
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, GSON.toJson(root), StandardCharsets.UTF_8);
    }

    private static Map<Identifier, Def> parse(JsonElement rootElement) {
        if (rootElement == null || !rootElement.isJsonObject()) {
            ModInfo.LOGGER.warn("ench_def.json root is not an object; using built-in defaults");
            return defaults();
        }
        Map<Identifier, Def> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> objectEntry : rootElement.getAsJsonObject().entrySet()) {
            Identifier id = Identifier.tryParse(objectEntry.getKey());
            if (id == null) {
                ModInfo.LOGGER.warn("ench_def.json: invalid enchantment id '{}', skipped", objectEntry.getKey());
                continue;
            }
            if (!ModInfo.MOD_ID.equals(id.getNamespace())) {
                ModInfo.LOGGER.warn("ench_def.json only controls {} enchantments; '{}' skipped", ModInfo.MOD_ID, id);
                continue;
            }
            if (!objectEntry.getValue().isJsonObject()) {
                ModInfo.LOGGER.warn("ench_def.json: '{}' is not an object, skipped", id);
                continue;
            }
            JsonObject object = objectEntry.getValue().getAsJsonObject();

            int weight = intField(object, "weight", 1);
            if (weight < 0) {
                ModInfo.LOGGER.warn("ench_def.json: '{}' has negative weight; disabled", id);
                weight = 0;
            }

            double cap = id.equals(SPECIAL_PROTECTION) ? DEFAULT_CAP : 1.0D;
            if (object.has("cap")) {
                double rawCap = doubleField(object, "cap", cap);
                cap = Math.clamp(rawCap, MIN_CAP, 1.0D);
                if (cap != rawCap) {
                    ModInfo.LOGGER.warn("ench_def.json: '{}' cap {} clamped to {}", id, rawCap, cap);
                }
            }

            List<LevelDef> levels = new ArrayList<>();
            JsonElement levelsElement = object.get("levels");
            if (levelsElement != null && !levelsElement.isJsonNull()) {
                if (!levelsElement.isJsonArray()) {
                    ModInfo.LOGGER.warn("ench_def.json: '{}' levels is not an array, ignored", id);
                } else {
                    for (JsonElement levelElement : levelsElement.getAsJsonArray()) {
                        if (!levelElement.isJsonObject()) {
                            ModInfo.LOGGER.warn("ench_def.json: '{}' has a non-object level entry, skipped", id);
                            continue;
                        }
                        JsonObject levelObject = levelElement.getAsJsonObject();
                        int level = intField(levelObject, "level", -1);
                        if (level < 1) {
                            ModInfo.LOGGER.warn("ench_def.json: '{}' has an invalid level entry, skipped", id);
                            continue;
                        }
                        boolean duplicate = levels.stream().anyMatch(existing -> existing.level() == level);
                        if (duplicate) {
                            ModInfo.LOGGER.warn("ench_def.json: '{}' duplicates level {}, skipped", id, level);
                            continue;
                        }
                        double chance = Math.max(0.0D, doubleField(levelObject, "chance", 1.0D));
                        double value = Math.clamp(doubleField(levelObject, "value", 0.0D), 0.0D, 1.0D);
                        levels.add(new LevelDef(level, chance, value));
                    }
                }
            }
            levels.sort(Comparator.comparingInt(LevelDef::level));
            result.put(id, new Def(id, weight, cap, List.copyOf(levels)));
        }
        return result;
    }

    private static int intField(JsonObject object, String name, int def) {
        JsonElement element = object.get(name);
        if (element == null || element.isJsonNull()) {
            return def;
        }
        try {
            return element.getAsInt();
        } catch (RuntimeException e) {
            ModInfo.LOGGER.warn("ench_def.json: invalid '{}' value '{}', using {}", name, element, def);
            return def;
        }
    }

    private static double doubleField(JsonObject object, String name, double def) {
        JsonElement element = object.get(name);
        if (element == null || element.isJsonNull()) {
            return def;
        }
        try {
            return element.getAsDouble();
        } catch (RuntimeException e) {
            ModInfo.LOGGER.warn("ench_def.json: invalid '{}' value '{}', using {}", name, element, def);
            return def;
        }
    }
}
