package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.damage.DamageScriptManager;
import me.stellarletter.enchants.damage.DamageScriptResult;
import me.stellarletter.enchants.damage.DamageScriptSettlement;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 玩家的 actuallyHurt 在 26.4 是不调用 super 的重写（额外处理饥饿消耗与 DAMAGE_ABSORBED /
 * DAMAGE_TAKEN 统计），所以单独注入。脚本的求值、绑定和辅助函数与 LivingEntity 版本共用。
 */
@Mixin(Player.class)
public abstract class PlayerDamageScriptMixin {
    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$settlePlayerDamageWithScript(
            ServerLevel level, DamageSource source, float damage, CallbackInfo ci) {
        DamageScriptManager manager = DamageScriptManager.get();
        Player self = (Player) (Object) this;
        if (!manager.isActive() || self.isInvulnerableTo(level, source)) {
            return;
        }

        DamageScriptResult result = DamageScriptSettlement.evaluateOrNull(self, level, source, damage);
        if (result == null) {
            return;
        }

        float finalDamage = (float) result.finalDamage();
        float absorbedDamage = (float) Math.min(result.absorbedDamage(), (double) self.getAbsorptionAmount());

        if (absorbedDamage > 0.0F) {
            self.setAbsorptionAmount(self.getAbsorptionAmount() - absorbedDamage);
            if (absorbedDamage < 3.4028235E37F) {
                self.awardStat(Stats.DAMAGE_ABSORBED, Math.round(absorbedDamage * 10.0F));
            }
        }

        if (finalDamage != 0.0F) {
            self.causeFoodExhaustion(source.getFoodExhaustion());
            self.getCombatTracker().recordDamage(source, finalDamage);
            self.setHealth(self.getHealth() - finalDamage);
            if (finalDamage < 3.4028235E37F) {
                self.awardStat(Stats.DAMAGE_TAKEN, Math.round(finalDamage * 10.0F));
            }
            self.gameEvent(GameEvent.ENTITY_DAMAGE);
        }
        ci.cancel();
    }
}
