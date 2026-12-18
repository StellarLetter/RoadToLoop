package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.potion.PotionStatusManager;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 伪翼滑翔：沿用原版鞘翅的判定（落地、乘坐 / 骑乘、悬浮效果、飞行能力为 false 之外的条件都会
 * 结束滑翔），只跳过“每 20 刻随机挑一件滑翔装备扣耐久”那一段——伪翼没有可扣耐久的装备，
 * 原版代码会拿到空装备槽而崩溃。
 *
 * <p>仍然执行原版的 {@code canGlide()} 终止检查（不满足时清掉滑翔标记），并保留每 10 刻的
 * {@code ELYTRA_GLIDE} 游戏事件，所以滑翔的开始 / 维持 / 终止条件与真实鞘翅一致；
 * 撞墙减速、攀爬等由 {@code travelFallFlying} 里的原版逻辑处理，未受影响。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityFallFlyingMixin {
    @Inject(method = "updateFallFlying", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$fakeWingsGlideWithoutGliderDamage(CallbackInfo ci) {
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
        // 与原版 Player#canGlide 等价（伪翼已经提供了“可滑翔装备”这一条）。
        if (player.getAbilities().flying
                || player.onGround()
                || player.isPassenger()
                || player.hasEffect(MobEffects.LEVITATION)) {
            player.stopFallFlying();
            ci.cancel();
            return;
        }
        int checkFallFlyTicks = self.getFallFlyingTicks() + 1;
        if (checkFallFlyTicks % 10 == 0) {
            self.gameEvent(GameEvent.ELYTRA_GLIDE);
        }
        ci.cancel();
    }
}
