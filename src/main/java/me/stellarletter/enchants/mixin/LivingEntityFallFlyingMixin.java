package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.potion.PotionStatusManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 原版 updateFallFlying 在服务端每隔 20 刻会随机挑一件滑翔装备扣耐久；伪翼滑翔时没有装备可挑，
 * 原版代码会拿到 null 设备槽而崩溃。只靠伪翼滑翔（没穿鞘翅）时跳过这段，保留清除摔落距离。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityFallFlyingMixin {
    @Inject(method = "updateFallFlying", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$skipGliderDamageForFakeWings(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide()) {
            return;
        }
        if (!(self instanceof Player player)) {
            return;
        }
        if (!PotionStatusManager.fakeWingsActive(player) || PotionStatusManager.wearsGlider(player)) {
            return;
        }
        self.checkFallDistanceAccumulation();
        ci.cancel();
    }
}
