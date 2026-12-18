package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.potion.PotionStatusManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 伪翼药水的滑翔不能用烟花加速（真正穿着鞘翅滑翔时不受影响）。
 */
@Mixin(FireworkRocketEntity.class)
public abstract class FireworkRocketEntityMixin {
    @Redirect(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;addDeltaMovement(DDD)V"
            )
    )
    private void roadtoloop$blockFireworkBoostForFakeWings(LivingEntity entity, double x, double y, double z) {
        if (entity instanceof Player player
                && PotionStatusManager.fakeWingsActive(player)
                && !PotionStatusManager.wearsGlider(player)) {
            return;
        }
        entity.addDeltaMovement(x, y, z);
    }
}
