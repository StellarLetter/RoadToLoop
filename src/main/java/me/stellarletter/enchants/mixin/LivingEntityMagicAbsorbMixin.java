package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.enchant.SpecialProtection;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 特殊保护：只改变有该附魔时的保护层上限（原版是 80%），没有该附魔时保持原版结果。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMagicAbsorbMixin {
    @Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"), cancellable = true)
    private void roadtoloop$applySpecialProtection(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        float vanilla = cir.getReturnValue();
        float adjusted = SpecialProtection.adjust(self, source, vanilla);
        if (adjusted != vanilla) {
            cir.setReturnValue(adjusted);
        }
    }
}
