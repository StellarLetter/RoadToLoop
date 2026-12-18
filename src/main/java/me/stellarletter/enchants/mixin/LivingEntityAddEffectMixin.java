package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.potion.ModPotions;
import me.stellarletter.enchants.potion.PotionKind;
import me.stellarletter.enchants.potion.PotionStatusManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 自定义药水的隐形幸运标记在这里被拦截，改写为真正的自定义状态。
 * 饮用、喷溅、滞留云雾最终都会调用 addEffect，所以一个注入点覆盖全部给药途径。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityAddEffectMixin {
    @Inject(
            method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void roadtoloop$interceptPotionMarker(
            MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> cir) {
        PotionKind kind = ModPotions.markerKind(effect);
        if (kind == null) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof ServerPlayer player)) {
            cir.setReturnValue(false);
            return;
        }
        PotionStatusManager.applyMarker(player, kind, effect.getDuration());
        cir.setReturnValue(true);
    }
}
