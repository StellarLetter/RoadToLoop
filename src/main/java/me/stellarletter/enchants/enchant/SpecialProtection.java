package me.stellarletter.enchants.enchant;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.config.EnchDef;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * 特殊保护（roadtoloop:special_protection）的减伤。
 *
 * <p>原版保护这一层仍按原版封顶 EPF 20（80% 减伤），保护 VI/VII 不会带来突破。只有目标穿着带特殊保护的
 * 护甲时，才把该层的总上限换成 ench_def.json 里的 cap，并加上各件护甲的逐级 value（按原版方式逐件求和）。
 * 抗性在保护层之前按原版乘算，不受影响。</p>
 */
public final class SpecialProtection {
    private SpecialProtection() {
    }

    /**
     * 在 {@code LivingEntity#getDamageAfterMagicAbsorb} 返回后调用。
     *
     * @param vanillaResult 已经过抗性和原版保护的伤害
     */
    public static float adjust(LivingEntity entity, DamageSource source, float vanillaResult) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return vanillaResult;
        }
        if (vanillaResult <= 0.0F) {
            return vanillaResult;
        }
        // 与原版附魔保护一致的绕过规则（bypasses_invulnerability 是原版 damage_protection 效果的要求）。
        if (source.is(DamageTypeTags.BYPASSES_EFFECTS)
                || source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return vanillaResult;
        }
        Holder<Enchantment> enchantment = serverLevel.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .get(ModInfo.enchantment("special_protection"))
                .orElse(null);
        if (enchantment == null) {
            return vanillaResult;
        }
        float special = totalValue(entity, enchantment);
        if (special <= 0.0F) {
            return vanillaResult;
        }
        float protection = EnchantmentHelper.getDamageProtection(serverLevel, entity, source);
        return apply(vanillaResult, protection, special, EnchDef.specialProtectionCap());
    }

    /** 各件护甲上的特殊保护按其等级查 value 后相加（与原版保护逐件叠加的方式一致）。 */
    static float totalValue(LivingEntity entity, Holder<Enchantment> enchantment) {
        float total = 0.0F;
        for (ItemStack stack : enchantment.value().getSlotItems(entity).values()) {
            int level = EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
            if (level > 0) {
                total += (float) EnchDef.specialProtectionValue(level);
            }
        }
        return total;
    }

    /**
     * 纯计算部分，便于单测。
     *
     * @param vanillaResult {@code LivingEntity#getDamageAfterMagicAbsorb} 的原版返回值（含抗性与原版保护）
     * @param protection    原版 {@code EnchantmentHelper.getDamageProtection} 返回的 EPF 总和（未封顶）
     * @param special       特殊保护逐件 value 之和（保护层的额外减伤比例）
     * @param cap           有特殊保护时保护层的总减伤上限
     */
    public static float apply(float vanillaResult, float protection, float special, double cap) {
        if (special <= 0.0F) {
            return vanillaResult;
        }
        float vanillaPart = Math.clamp(protection, 0.0F, 20.0F) / 25.0F;
        // 反推抗性结算后的伤害：vanillaResult 已经乘过 (1 - vanillaPart)。
        float postResistance = vanillaPart > 0.0F ? vanillaResult / (1.0F - vanillaPart) : vanillaResult;
        float capF = (float) Math.clamp(cap, 0.8D, 1.0D);
        float total = Math.min(vanillaPart + special, capF);
        return Math.max(0.0F, postResistance * (1.0F - total));
    }
}
