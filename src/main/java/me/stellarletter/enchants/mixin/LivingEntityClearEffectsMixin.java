package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.potion.PotionStatusManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 喝牛奶 / {@code /effect clear} / 死亡都会走到 removeAllEffects，自定义状态跟着一起清掉。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityClearEffectsMixin {
    @Inject(method = "removeAllEffects()Z", at = @At("RETURN"))
    private void roadtoloop$clearCustomPotionStatus(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer player) {
            PotionStatusManager.clearAll(player);
        }
    }
}
