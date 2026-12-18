package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.cost.CostStatusManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 攻击时主手武器视为“被使用”，用于触发灼热装备的灼烧。 */
@Mixin(Player.class)
public abstract class PlayerCostMixin {
    @Inject(method = "attack", at = @At("HEAD"))
    private void roadtoloop$costOnAttack(Entity target, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self instanceof ServerPlayer serverPlayer) {
            CostStatusManager.onItemUsed(serverPlayer, self.getMainHandItem());
        }
    }
}
