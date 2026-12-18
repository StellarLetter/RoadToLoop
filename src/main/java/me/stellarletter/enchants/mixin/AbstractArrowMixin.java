package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.enchant.HomingHandler;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void roadtoloop$applyHoming(CallbackInfo ci) {
        HomingHandler.onArrowTick((AbstractArrow) (Object) this);
    }
}
