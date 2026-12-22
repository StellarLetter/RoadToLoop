package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.client.ClientCostState;
import me.stellarletter.enchants.cost.CostKind;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 有 mod 客户端：收到服务器同步的“沉重”后，本地直接禁止疾跑。
 * 无 mod 客户端无法执行这段代码，改由服务端把下发的饱食度锁到不能疾跑。
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerCostMixin {
    @Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$blockSprintStart(CallbackInfoReturnable<Boolean> cir) {
        if (ClientCostState.has(CostKind.HEAVINESS)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "aiStep", at = @At("RETURN"))
    private void roadtoloop$stopSprinting(CallbackInfo ci) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (ClientCostState.has(CostKind.HEAVINESS) && self.isSprinting()) {
            self.setSprinting(false);
        }
    }
}
