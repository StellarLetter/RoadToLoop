package me.stellarletter.enchants.paper;

import io.papermc.paper.potion.PotionMix;
import me.stellarletter.enchants.potion.ModPotions;
import me.stellarletter.enchants.potion.PotionForm;
import me.stellarletter.enchants.potion.PotionKind;
import me.stellarletter.enchants.potion.PotionVersion;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.potion.PotionBrewer;

import java.util.Optional;

/**
 * Registers the custom brewing recipes that Fabric gets from
 * {@code data/roadtoloop/recipe/brewing/*.json}. The table mirrors
 * {@code tools/generate_potion_recipes.py}: awkward + ingredient -> base, redstone/glowstone
 * for long/strong, gunpowder/dragon's breath for splash/lingering, and the fermented spider
 * eye conversions. Inputs are predicate choices so vanilla potions keep using vanilla mixes.
 */
@SuppressWarnings({"removal", "deprecation"})
final class PaperPotionBrewing {
    private static boolean registered;

    private PaperPotionBrewing() {
    }

    static synchronized void register(RoadToLoopPlugin plugin) {
        if (registered) {
            return;
        }
        PotionBrewer brewer = Bukkit.getPotionBrewer();

        // awkward + special ingredient -> base potion (the nether wart step is vanilla).
        for (PotionKind kind : PotionKind.values()) {
            Material ingredient = ingredient(kind);
            if (ingredient != null) {
                add(plugin, brewer, "potion_" + kind.id() + "_base", awkwardInput(),
                        ingredient, kind, PotionVersion.BASE, PotionForm.POTION);
            }
        }

        for (PotionKind kind : PotionKind.values()) {
            if (kind.supports(PotionVersion.LONG)) {
                add(plugin, brewer, "potion_" + kind.id() + "_long",
                        customInput(kind, PotionVersion.BASE, PotionForm.POTION),
                        Material.REDSTONE, kind, PotionVersion.LONG, PotionForm.POTION);
            }
            if (kind.supports(PotionVersion.STRONG)) {
                add(plugin, brewer, "potion_" + kind.id() + "_strong",
                        customInput(kind, PotionVersion.BASE, PotionForm.POTION),
                        Material.GLOWSTONE_DUST, kind, PotionVersion.STRONG, PotionForm.POTION);
            }
        }

        // Gunpowder -> splash, dragon's breath -> lingering, for every version.
        for (PotionKind kind : PotionKind.values()) {
            for (PotionVersion version : PotionVersion.values()) {
                if (!kind.supports(version)) {
                    continue;
                }
                String base = "potion_" + kind.id() + "_" + version.name().toLowerCase();
                add(plugin, brewer, base + "_splash",
                        customInput(kind, version, PotionForm.POTION),
                        Material.GUNPOWDER, kind, version, PotionForm.SPLASH);
                add(plugin, brewer, base + "_lingering",
                        customInput(kind, version, PotionForm.SPLASH),
                        Material.DRAGON_BREATH, kind, version, PotionForm.LINGERING);
            }
        }

        // Fermented spider eye conversions (same tier, any form).
        PotionKind[][] conversions = {
                {PotionKind.DANGER, PotionKind.PEACE},
                {PotionKind.GLOW, PotionKind.MARK},
                {PotionKind.MARK, PotionKind.GLOW}
        };
        for (PotionKind[] conversion : conversions) {
            for (PotionVersion version : PotionVersion.values()) {
                if (!conversion[0].supports(version) || !conversion[1].supports(version)) {
                    continue;
                }
                for (PotionForm form : PotionForm.values()) {
                    String name = "potion_" + conversion[0].id() + "_to_" + conversion[1].id()
                            + "_" + version.name().toLowerCase() + form.nameSuffix().replace('.', '_');
                    add(plugin, brewer, name, customInput(conversion[0], version, form),
                            Material.FERMENTED_SPIDER_EYE, conversion[1], version, form);
                }
            }
        }
        registered = true;
    }

    private static void add(
            RoadToLoopPlugin plugin,
            PotionBrewer brewer,
            String name,
            RecipeChoice input,
            Material ingredient,
            PotionKind kind,
            PotionVersion version,
            PotionForm form) {
        NamespacedKey key = new NamespacedKey(plugin, name);
        // Add is idempotent across plugin reloads: drop the previous mix with the same key first.
        brewer.removePotionMix(key);
        brewer.addPotionMix(new PotionMix(key,
                CraftItemStack.asBukkitCopy(ModPotions.create(kind, version, form)),
                input, new RecipeChoice.MaterialChoice(ingredient)));
    }

    private static Material ingredient(PotionKind kind) {
        return switch (kind) {
            case REACH -> Material.ECHO_SHARD;
            case FAKE_WINGS -> Material.FEATHER;
            case DANGER -> Material.BONE_MEAL;
            case GLOW -> Material.GLOW_BERRIES;
            case MARK -> Material.GLOW_INK_SAC;
            case SCALES -> Material.ARMADILLO_SCUTE;
            case SATURATION -> Material.HONEY_BOTTLE;
            case PEACE -> null;
        };
    }

    private static RecipeChoice awkwardInput() {
        return PotionMix.createPredicateChoice(stack -> {
            ItemStack nms = CraftItemStack.asNMSCopy(stack);
            if (nms == null || !nms.is(Items.POTION)) {
                return false;
            }
            PotionContents contents = nms.get(DataComponents.POTION_CONTENTS);
            return contents != null && contents.is(Potions.AWKWARD);
        });
    }

    private static RecipeChoice customInput(PotionKind kind, PotionVersion version, PotionForm form) {
        return PotionMix.createPredicateChoice(stack -> matches(stack, kind, version, form));
    }

    private static boolean matches(
            org.bukkit.inventory.ItemStack stack, PotionKind kind, PotionVersion version, PotionForm form) {
        ItemStack nms = CraftItemStack.asNMSCopy(stack);
        if (nms == null || !nms.is(form.item())) {
            return false;
        }
        PotionContents contents = nms.get(DataComponents.POTION_CONTENTS);
        if (contents == null) {
            return false;
        }
        Optional<ModPotions.Applied> applied = ModPotions.identify(contents);
        if (applied.isEmpty() || applied.get().kind() != kind || applied.get().version() != version) {
            return false;
        }
        int duration = kind.durationTicks(version);
        if (contents.customEffects().size() != ModPotions.effectsFor(kind, version).size()) {
            return false;
        }
        for (var effect : contents.customEffects()) {
            if (effect.getDuration() != duration) {
                return false;
            }
        }
        return true;
    }
}
