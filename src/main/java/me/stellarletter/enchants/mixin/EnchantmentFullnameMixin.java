package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.enchant.EnchantmentUtil;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Special enchantment names (the mod's custom enchantments and any level above the registered
 * vanilla maximum) are pink, fading to a grayer pink the further the level is below the
 * enchantment's highest level. This covers item and enchanted-book tooltips and the
 * enchanting-table offer clue, which all build their text through
 * {@link Enchantment#getFullname(Holder, int)}. Display only: server data is unchanged.
 */
@Mixin(Enchantment.class)
public abstract class EnchantmentFullnameMixin {
    @Inject(method = "getFullname", at = @At("RETURN"), cancellable = true)
    private static void roadtoloop$colorSpecialFullname(
            Holder<Enchantment> enchantment,
            int level,
            CallbackInfoReturnable<Component> cir
    ) {
        if (EnchantmentUtil.isSpecial(enchantment, level)) {
            cir.setReturnValue(cir.getReturnValue().copy()
                    .withColor(EnchantmentUtil.specialColor(enchantment, level)));
        }
    }
}
