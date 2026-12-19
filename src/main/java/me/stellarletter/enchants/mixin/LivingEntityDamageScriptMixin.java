package me.stellarletter.enchants.mixin;

import me.stellarletter.enchants.damage.DamageScriptAccess;
import me.stellarletter.enchants.damage.DamageScriptManager;
import me.stellarletter.enchants.damage.DamageScriptResult;
import me.stellarletter.enchants.damage.DamageScriptSettlement;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在 LivingEntity#actuallyHurt 开头接管非玩家目标的伤害结算（会继续调用 super 的子类，
 * 如 Animal / Camel / Armadillo，也会经过这里）。玩家目标的 actuallyHurt 是不调用 super 的重写，
 * 由 PlayerDamageScriptMixin 单独覆盖。脚本拿到的是进入护甲计算前的伤害和完整原始数据；
 * 成功执行后由脚本决定扣血伤害与吸收护盾消耗。未启用、未成功加载或执行失败时保持原版逻辑不动。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageScriptMixin implements DamageScriptAccess {
    @Invoker("getDamageAfterArmorAbsorb")
    public abstract float roadtoloop$damageAfterArmorAbsorb(DamageSource source, float damage);

    @Invoker("getDamageAfterMagicAbsorb")
    public abstract float roadtoloop$damageAfterMagicAbsorb(DamageSource source, float damage);

    @Invoker("hurtArmor")
    public abstract void roadtoloop$hurtArmor(DamageSource source, float damage);

    @Shadow
    public abstract float getAbsorptionAmount();

    @Shadow
    public abstract void setAbsorptionAmount(float amount);

    @Shadow
    public abstract float getHealth();

    @Shadow
    public abstract void setHealth(float health);

    @Shadow
    public abstract CombatTracker getCombatTracker();

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$settleDamageWithScript(
            ServerLevel level, DamageSource source, float damage, CallbackInfo ci) {
        DamageScriptManager manager = DamageScriptManager.get();
        LivingEntity self = (LivingEntity) (Object) this;
        if (!manager.isActive() || self.isInvulnerableTo(level, source)) {
            return;
        }

        DamageScriptResult result = DamageScriptSettlement.evaluateOrNull(self, level, source, damage);
        if (result == null) {
            // 脚本未启用/未加载/执行失败：保留原版 actuallyHurt。
            return;
        }

        float finalDamage = (float) result.finalDamage();
        float absorbedDamage = (float) Math.min(result.absorbedDamage(), (double) self.getAbsorptionAmount());

        if (absorbedDamage > 0.0F) {
            self.setAbsorptionAmount(self.getAbsorptionAmount() - absorbedDamage);
            if (source.getEntity() instanceof ServerPlayer serverPlayer
                    && absorbedDamage < 3.4028235E37F) {
                serverPlayer.awardStat(Stats.DAMAGE_DEALT_ABSORBED, Math.round(absorbedDamage * 10.0F));
            }
        }

        if (finalDamage != 0.0F) {
            self.getCombatTracker().recordDamage(source, finalDamage);
            self.setHealth(self.getHealth() - finalDamage);
            self.gameEvent(GameEvent.ENTITY_DAMAGE);
        }
        ci.cancel();
    }
}
