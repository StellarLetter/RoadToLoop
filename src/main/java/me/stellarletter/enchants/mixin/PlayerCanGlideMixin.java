package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.potion.PotionStatusManager;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 伪翼药水：没有鞘翅时也能进入滑翔状态。客户端（装了模组）与专用服务器都通过这个判定；
 * 没装模组的客户端本地不会请求起飞，所以伪翼只对模组客户端生效。
 */
@Mixin(Player.class)
public abstract class PlayerCanGlideMixin {
    @Inject(method = "canGlide", at = @At("RETURN"), cancellable = true)
    private void roadtoloop$fakeWingsCanGlide(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            return;
        }
        Player self = (Player) (Object) this;
        if (!PotionStatusManager.fakeWingsActive(self)) {
            return;
        }
        if (self.getAbilities().flying || self.onGround() || self.isPassenger() || self.hasEffect(MobEffects.LEVITATION)) {
            return;
        }
        cir.setReturnValue(true);
    }
}
