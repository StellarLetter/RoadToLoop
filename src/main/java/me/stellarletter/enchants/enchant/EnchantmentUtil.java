package me.stellarletter.enchants.enchant;

import me.stellarletter.enchants.ModInfo;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

public final class EnchantmentUtil {
    private EnchantmentUtil() {
    }

    public static int level(Level level, ItemStack stack, ResourceKey<Enchantment> key) {
        // 26.4 的 AbstractArrow#getWeaponItem() 会把从未记录武器的箭返回为 null
        // （刷新/发射器/骷髅箭、弓损坏后等），这里与空栈一样视为没有附魔。
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        var registry = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        return registry.get(key)
                .map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, stack))
                .orElse(0);
    }

    /** Custom enchantments are the ones defined by this mod (`roadtoloop` namespace). */
    public static boolean isCustom(Holder<Enchantment> enchantment) {
        return enchantment.unwrapKey()
                .map(ResourceKey::identifier)
                .map(EnchantmentUtil::isCustom)
                .orElse(false);
    }

    public static boolean isCustom(Identifier id) {
        return ModInfo.MOD_ID.equals(id.getNamespace());
    }

    /**
     * A "special" enchantment is either a custom enchantment or a level above the registered
     * vanilla maximum. Special enchantment names are always shown in pink (light purple).
     */
    public static boolean isSpecial(Holder<Enchantment> enchantment, int level) {
        return isCustom(enchantment) || isOverLimit(level, enchantment.value().getMaxLevel());
    }

    /** A level above the registered maximum is an "over-limit" enchantment. */
    public static boolean isOverLimit(int level, int maxLevel) {
        return level > maxLevel;
    }
}
