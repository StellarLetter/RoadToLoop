package me.stellarletter.enchants.potion;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.PotionContents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ModPotionsTest {
    private static final Path RECIPE_DIR = Path.of("src/main/resources/data/roadtoloop/recipe/brewing");
    private static final Pattern SIMPLE = Pattern.compile("^potion_([a-z_]+)_(base|long|strong)(?:_(splash|lingering))?$");
    private static final Pattern CONVERSION = Pattern.compile(
            "^potion_([a-z_]+)_to_([a-z_]+)_(base|long)(?:_(splash|lingering))?$");
    private static final Map<String, String> INGREDIENTS = Map.of(
            "reach", "minecraft:echo_shard",
            "fake_wings", "minecraft:feather",
            "danger", "minecraft:bone_meal",
            "glow", "minecraft:glow_berries",
            "mark", "minecraft:glow_ink_sac",
            "scales", "minecraft:armadillo_scute",
            "saturation", "minecraft:honey_bottle"
    );

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void durationsMatchDesign() {
        Map<PotionKind, int[]> expected = Map.of(
                PotionKind.REACH, new int[]{1800, 4200, 0},
                PotionKind.FAKE_WINGS, new int[]{3600, 9600, 0},
                PotionKind.DANGER, new int[]{1800, 4200, 0},
                PotionKind.PEACE, new int[]{1800, 4200, 0},
                PotionKind.GLOW, new int[]{3600, 9600, 0},
                PotionKind.MARK, new int[]{1800, 4200, 0},
                PotionKind.SCALES, new int[]{3600, 0, 3600},
                PotionKind.SATURATION, new int[]{1, 0, 0}
        );
        for (PotionKind kind : PotionKind.values()) {
            int[] ticks = expected.get(kind);
            assertEquals(ticks[0], kind.durationTicks(PotionVersion.BASE), kind + " base");
            assertEquals(ticks[1] > 0, kind.supports(PotionVersion.LONG), kind + " long support");
            assertEquals(ticks[2] > 0, kind.supports(PotionVersion.STRONG), kind + " strong support");
            if (ticks[1] > 0) {
                assertEquals(ticks[1], kind.durationTicks(PotionVersion.LONG), kind + " long");
            }
            if (ticks[2] > 0) {
                assertEquals(ticks[2], kind.durationTicks(PotionVersion.STRONG), kind + " strong");
            }
        }
    }

    @Test
    void potionContentsRoundTripThroughIdentify() {
        for (PotionKind kind : PotionKind.values()) {
            for (PotionVersion version : PotionVersion.values()) {
                if (!kind.supports(version)) {
                    continue;
                }
                PotionContents contents = new PotionContents(
                        Optional.empty(),
                        Optional.of(0xFF000000 | kind.color()),
                        ModPotions.effectsFor(kind, version),
                        Optional.empty());
                assertTrue(contents.potion().isEmpty(), "custom potions must not carry a vanilla potion id");
                Optional<ModPotions.Applied> applied = ModPotions.identify(contents);
                assertTrue(applied.isPresent(), kind + "/" + version);
                assertEquals(kind, applied.get().kind());
                assertEquals(version, applied.get().version());
            }
        }
    }

    @Test
    void vanillaPotionsAreNotIdentifiedAsCustom() {
        PotionContents awkward = new PotionContents(net.minecraft.world.item.alchemy.Potions.AWKWARD);
        assertTrue(ModPotions.identify(awkward).isEmpty());
        PotionContents luck = new PotionContents(net.minecraft.world.item.alchemy.Potions.LUCK);
        assertTrue(ModPotions.identify(luck).isEmpty());
    }

    @Test
    void recipesCoverEveryVersionAndMatchDefinitions() throws IOException {
        int checked = 0;
        int expected = 0;
        for (PotionKind kind : PotionKind.values()) {
            for (PotionVersion version : PotionVersion.values()) {
                if (kind.supports(version)) {
                    expected += 2; // splash + lingering（饮用形态的配方文件在下面按名字检查）
                }
            }
        }
        for (PotionKind kind : PotionKind.values()) {
            for (PotionVersion version : PotionVersion.values()) {
                if (!kind.supports(version)) {
                    continue;
                }
                for (PotionForm form : List.of(PotionForm.SPLASH, PotionForm.LINGERING)) {
                    String suffix = form == PotionForm.SPLASH ? "_splash" : "_lingering";
                    Path file = RECIPE_DIR.resolve("potion_" + kind.id() + "_"
                            + version.name().toLowerCase() + suffix + ".json");
                    assertTrue(Files.exists(file), "missing recipe " + file);
                    checked++;
                    JsonObject root = parse(file);
                    assertEquals("minecraft:brewing", root.get("type").getAsString());
                    assertEquals(form == PotionForm.SPLASH ? "minecraft:splash_potion" : "minecraft:lingering_potion",
                            root.getAsJsonObject("output").get("id").getAsString());
                    ModPotions.Applied applied = identifyOutput(root);
                    assertEquals(kind, applied.kind(), file.toString());
                    assertEquals(version, applied.version(), file.toString());
                }
            }
        }
        assertEquals(expected, checked);

        // 按 name 的其余配方（awkward 起始、红石延长、萤石强化、发酵蛛眼转化）也要标识正确
        List<Path> files;
        try (var stream = Files.list(RECIPE_DIR)) {
            files = stream.filter(p -> p.toString().endsWith(".json")).toList();
        }
        for (Path file : files) {
            String name = file.getFileName().toString().replace(".json", "");
            if (name.endsWith("_splash") || name.endsWith("_lingering")) {
                continue; // 已在上面检查
            }
            Matcher conversion = CONVERSION.matcher(name);
            Matcher simple = SIMPLE.matcher(name);
            PotionKind expectedKind;
            PotionVersion expectedVersion;
            if (conversion.matches()) {
                expectedKind = PotionKind.byId(conversion.group(2));
                expectedVersion = PotionVersion.valueOf(conversion.group(3).toUpperCase());
            } else if (simple.matches()) {
                expectedKind = PotionKind.byId(simple.group(1));
                expectedVersion = PotionVersion.valueOf(simple.group(2).toUpperCase());
            } else {
                throw new AssertionError("unexpected recipe file name: " + name);
            }
            JsonObject root = parse(file);
            assertEquals("minecraft:brewing", root.get("type").getAsString());
            ModPotions.Applied applied = identifyOutput(root);
            assertEquals(expectedKind, applied.kind(), file.toString());
            assertEquals(expectedVersion, applied.version(), file.toString());

            if (simple.matches() && simple.group(2).equals("base") && !name.contains("_to_")) {
                String kindId = simple.group(1);
                JsonObject input = root.getAsJsonObject("input");
                assertEquals("minecraft:awkward",
                        input.getAsJsonObject("potion_contents").get("potions").getAsString(), name);
                if (INGREDIENTS.containsKey(kindId)) {
                    assertEquals(INGREDIENTS.get(kindId), root.getAsJsonObject("reagent").get("item").getAsString(), name);
                } else {
                    assertEquals("peace", kindId, "only peace has no awkward recipe");
                }
            }
        }
        assertEquals(62, files.size());
    }

    private static JsonObject parse(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static ModPotions.Applied identifyOutput(JsonObject root) {
        JsonArray effects = root.getAsJsonObject("output").getAsJsonObject("components")
                .getAsJsonObject("minecraft:potion_contents").getAsJsonArray("custom_effects");
        JsonArray array = effects;
        List<MobEffectInstance> instances = new ArrayList<>();
        for (JsonElement element : array) {
            JsonObject effect = element.getAsJsonObject();
            Identifier id = Identifier.parse(effect.get("id").getAsString());
            Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.get(id)
                    .orElseThrow(() -> new AssertionError("unknown effect " + id));
            int amplifier = effect.has("amplifier") ? effect.get("amplifier").getAsInt() : 0;
            int duration = effect.has("duration") ? effect.get("duration").getAsInt() : 0;
            boolean ambient = effect.has("ambient") && effect.get("ambient").getAsBoolean();
            boolean showParticles = !effect.has("show_particles") || effect.get("show_particles").getAsBoolean();
            boolean showIcon = effect.has("show_icon") && effect.get("show_icon").getAsBoolean();
            instances.add(new MobEffectInstance(holder, duration, amplifier, ambient, showParticles, showIcon));
        }
        PotionContents contents = new PotionContents(Optional.empty(), Optional.empty(), instances, Optional.empty());
        return ModPotions.identify(contents).orElseThrow(() -> new AssertionError("output is not a custom potion"));
    }
}
