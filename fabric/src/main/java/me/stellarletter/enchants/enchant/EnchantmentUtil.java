package me.stellarletter.enchants.enchant;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.table.AscensionTable;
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
     * vanilla maximum. Special enchantment names are shown in a pink ramp that gets grayer the
     * further the level is below the enchantment's highest level (see {@link #specialColor}).
     */
    public static boolean isSpecial(Holder<Enchantment> enchantment, int level) {
        return isCustom(enchantment) || isOverLimit(level, enchantment.value().getMaxLevel());
    }

    /** A level above the registered maximum is an "over-limit" enchantment. */
    public static boolean isOverLimit(int level, int maxLevel) {
        return level > maxLevel;
    }

    /** 特殊附魔名称的粉色阶：下标 = 距该附魔最高级差几级，最灰档以下统一取最灰档。 */
    private static final int[] SPECIAL_COLORS = {0xFF55FF, 0xE264E1, 0xC673C4, 0xA983A6};

    /**
     * 特殊附魔名称的颜色：以该附魔的最高级为基准（升格附魔取升格上限，其余取注册的最高级），
     * 每比最高级低一级就灰一档，但保持粉紫色；最高级及以上为现行的亮粉色。
     */
    public static int specialColor(Holder<Enchantment> enchantment, int level) {
        int maxLevel = enchantment.unwrapKey()
                .map(AscensionTable::targetMax)
                .orElseGet(() -> enchantment.value().getMaxLevel());
        return specialColor(level, maxLevel);
    }

    /** {@link #specialColor(Holder, int)} 的可测试核心。 */
    public static int specialColor(int level, int maxLevel) {
        int distance = Math.max(0, maxLevel - level);
        return SPECIAL_COLORS[Math.min(distance, SPECIAL_COLORS.length - 1)];
    }
}
