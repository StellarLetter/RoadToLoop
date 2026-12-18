package me.stellarletter.enchants.enchant;

import me.stellarletter.enchants.ModInfo;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class RallyHandler {
    private RallyHandler() {
    }

    public static float adjustDisableSeconds(Level level, float seconds, ItemStack shieldStack) {
        int levelValue = EnchantmentUtil.level(level, shieldStack, ModInfo.enchantment("rally"));
        if (levelValue <= 0) {
            return seconds;
        }
        float factor = Math.max(0.0F, 1.0F - 0.1F * Math.min(levelValue, 10));
        return seconds * factor;
    }
}
