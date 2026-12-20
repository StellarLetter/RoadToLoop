package me.stellarletter.enchants.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import me.stellarletter.enchants.damage.DamageProduction;
import me.stellarletter.enchants.damage.DamageScriptAccess;
import me.stellarletter.enchants.damage.DamageScriptManager;
import me.stellarletter.enchants.damage.DamageScriptPhase;
import me.stellarletter.enchants.damage.DamageScriptResult;
import me.stellarletter.enchants.damage.DamageScriptSettlement;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * 在 LivingEntity#actuallyHurt 开头接管非玩家目标的伤害结算（会继续调用 super 的子类，
 * 如 Animal / Camel / Armadillo，也会经过这里）。玩家目标的 actuallyHurt 是不调用 super 的重写，
 * 由 PlayerDamageScriptMixin 单独覆盖。伤害产生脚本：非玩家实体的 stabAttack 与 hurtServer 入口兜底
 * 在这里接管；玩家的对应路径在 PlayerDamageScriptMixin。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageScriptMixin implements DamageScriptAccess {
    @Invoker("getDamageAfterArmorAbsorb")
    public abstract float roadtoloop$damageAfterArmorAbsorb(DamageSource source, float damage);

    @Invoker("getDamageAfterMagicAbsorb")
    public abstract float roadtoloop$damageAfterMagicAbsorb(DamageSource source, float damage);

    @Invoker("hurtArmor")
    public abstract void roadtoloop$hurtArmor(DamageSource source, float damage);

    @Accessor("autoSpinAttackDmg")
    public abstract float roadtoloop$autoSpinAttackDamage();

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
        if (!manager.isActive(DamageScriptPhase.SETTLEMENT) || self.isInvulnerableTo(level, source)) {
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

    /** 非玩家受伤入口的兜底；玩家路径由 PlayerDamageScriptMixin 处理，已由攻击位置算过的调用会跳过。 */
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float roadtoloop$produceHurtDamage(
            float damage, ServerLevel level, DamageSource source, float originalDamage) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof Player || DamageProduction.isScripted(self, source)) {
            return damage;
        }
        Float produced = DamageProduction.evaluateOrNull(
                self, level, source, damage, "other", damage, source.getWeaponItem(), Map.of());
        return produced == null ? damage : produced;
    }

    @WrapOperation(method = "stabAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean roadtoloop$produceStabDamage(
            Entity target, ServerLevel level, DamageSource source, float damage, Operation<Boolean> original,
            @Local(argsOnly = true) EquipmentSlot weaponSlot,
            @Local(argsOnly = true) float baseDamage) {
        LivingEntity self = (LivingEntity) (Object) this;
        Float produced = DamageProduction.evaluateOrNull(
                target, level, source, damage, "stab", baseDamage, self.getItemBySlot(weaponSlot), Map.of());
        float applied = produced == null ? damage : produced;
        DamageProduction.enterScripted(target, source);
        try {
            return original.call(target, level, source, applied);
        } finally {
            DamageProduction.exitScripted();
        }
    }
}
