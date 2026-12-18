package me.stellarletter.enchants.client;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.table.AscensionTable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Client-side helpers that recognise a special enchanting-table offer and describe its crimson
 * experience requirement. Enchantment clues are already synced by the server: a special offer is
 * either a custom enchantment or an above-vanilla-maximum level, so no extra payload is needed.
 */
public final class EnchantTableCrimson {
    /** Light crimson used for the crimson numbers on an active special offer. */
    public static final int ACTIVE_TEXT_COLOR = 0xFFFF6B6B;
    /** Smallest width worth drawing Galactic glyphs into. */
    public static final int MIN_GLYPH_WIDTH = 8;

    private EnchantTableCrimson() {
    }

    public static boolean isSpecial(EnchantmentMenu menu, int index) {
        if (index < 0 || index >= menu.costs.length || menu.costs[index] <= 0) {
            return false;
        }
        int clueId = menu.enchantClue[index];
        int clueLevel = menu.levelClue[index];
        if (clueId < 0 || clueLevel < 0) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return false;
        }
        Registry<Enchantment> registry = minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder.Reference<Enchantment> holder = registry.get(clueId).orElse(null);
        if (holder == null) {
            return false;
        }
        if (clueLevel > holder.value().getMaxLevel()) {
            return true;
        }
        Identifier id = registry.getKey(holder.value());
        return id != null
                && ModInfo.MOD_ID.equals(id.getNamespace())
                && Arrays.asList(AscensionTable.CUSTOM_ENCHANTMENTS).contains(id.getPath());
    }

    /** The level shown next to the option; the player must hold this many crimson levels. */
    public static int requirement(EnchantmentMenu menu, int index) {
        return menu.costs[index];
    }

    /** The vanilla per-use level cost (1/2/3), charged again as crimson levels. */
    public static int cost(int index) {
        return index + 1;
    }

    public static String key(String path) {
        return ModInfo.MOD_ID + "." + path;
    }

    /**
     * Vanilla tooltip content (clue, lapis/level costs) plus one crimson line in the same style as
     * vanilla's "+ N级经验": the crimson cost when the player has enough crimson levels, or the red
     * crimson level requirement when they do not.
     */
    public static Tooltip buildTooltip(EnchantmentMenu menu, int index, Component clue) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.player.hasInfiniteMaterials()) {
            return Tooltip.create(clue, null);
        }
        int gold = menu.getGoldCount();
        int requirement = menu.costs[index];
        int cost = cost(index);
        List<Component> lines = new ArrayList<>();
        if (minecraft.player.experienceLevel < requirement) {
            lines.add(Component.translatable("container.enchant.level.requirement", requirement)
                    .withStyle(ChatFormatting.RED));
        } else {
            lines.add((cost == 1
                    ? Component.translatable("container.enchant.lapis.one")
                    : Component.translatable("container.enchant.lapis.many", cost))
                    .withStyle(gold >= cost ? ChatFormatting.GRAY : ChatFormatting.RED));
            lines.add((cost == 1
                    ? Component.translatable("container.enchant.level.one")
                    : Component.translatable("container.enchant.level.many", cost))
                    .withStyle(ChatFormatting.GRAY));
        }
        if (ClientCrimsonState.level() >= requirement) {
            lines.add(Component.translatable(key("enchant.crimson_cost"), cost)
                    .withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable(key("enchant.crimson_requirement"), requirement)
                    .withStyle(ChatFormatting.RED));
        }
        Component costText = CommonComponents.joinLines(lines);
        return Tooltip.create(CommonComponents.joinLines(clue, CommonComponents.EMPTY, costText), costText);
    }
}
