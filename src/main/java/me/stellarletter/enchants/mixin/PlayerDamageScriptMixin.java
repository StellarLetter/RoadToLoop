package me.stellarletter.enchants.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import me.stellarletter.enchants.damage.DamageProduction;
import me.stellarletter.enchants.damage.DamageScriptManager;
import me.stellarletter.enchants.damage.DamageScriptPhase;
import me.stellarletter.enchants.damage.DamageScriptResult;
import me.stellarletter.enchants.damage.DamageScriptSettlement;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * 玩家：actuallyHurt 在 26.4 是不调用 super 的重写（额外处理饥饿消耗与 DAMAGE_ABSORBED /
 * DAMAGE_TAKEN 统计），所以结算脚本单独注入；玩家伤害产生脚本在近战、横扫、突刺的 hurt 调用前接管，
 * 并在 hurtServer 入口对未被上述位置接管的伤害（kind = "other"）兜底。
 */
@Mixin(Player.class)
public abstract class PlayerDamageScriptMixin {
    @Invoker("canCriticalAttack")
    protected abstract boolean roadtoloop$canCriticalAttack(Entity entity);

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void roadtoloop$settlePlayerDamageWithScript(
            ServerLevel level, DamageSource source, float damage, CallbackInfo ci) {
        DamageScriptManager manager = DamageScriptManager.get();
        Player self = (Player) (Object) this;
        if (!manager.isActive(DamageScriptPhase.SETTLEMENT) || self.isInvulnerableTo(level, source)) {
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

    /** 玩家受伤入口的兜底：没有被近战/横扫/突刺/弹射物接管路径处理的伤害以 kind = "other" 运行产生脚本。 */
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float roadtoloop$producePlayerHurtDamage(
            float damage, ServerLevel level, DamageSource source, float originalDamage) {
        Player self = (Player) (Object) this;
        if (DamageProduction.isScripted(self, source)) {
            return damage;
        }
        Float produced = DamageProduction.evaluateOrNull(
                (Player) (Object) this, level, source, damage, "other", damage, source.getWeaponItem(), Map.of());
        return produced == null ? damage : produced;
    }

    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean roadtoloop$produceMeleeDamage(
            Entity target, DamageSource source, float damage, Operation<Boolean> original,
            // Player#attack 在计算完攻击蓄力后才调用 onAttack() 把蓄力 ticker 清零，
            // 所以必须在调用点捕获原版算好的攻击蓄力，而不是在 hurt 时重新查询。
            @Local(index = 5) float attackStrengthScale) {
        Player self = (Player) (Object) this;
        if (!(self.level() instanceof ServerLevel level)) {
            return original.call(target, source, damage);
        }
        float scale = attackStrengthScale;
        float baseDamage = self.isAutoSpinAttack()
                ? ((me.stellarletter.enchants.damage.DamageScriptAccess) self).roadtoloop$autoSpinAttackDamage()
                : (float) self.getAttributeValue(Attributes.ATTACK_DAMAGE);
        Map<String, Object> extra = Map.of(
                "attack_strength_scale", (double) scale,
                "critical", scale > 0.9F && this.roadtoloop$canCriticalAttack(target));
        return this.roadtoloop$applyProducedDamage(
                target, level, source, damage, "player_melee", baseDamage, self.getWeaponItem(), extra, original);
    }

    @WrapOperation(method = "doSweepAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean roadtoloop$produceSweepDamage(
            LivingEntity target, ServerLevel level, DamageSource source, float damage, Operation<Boolean> original,
            @Local(argsOnly = true, ordinal = 0) float baseDamage,
            @Local(argsOnly = true, ordinal = 1) float attackStrengthScale) {
        Map<String, Object> extra = Map.of("attack_strength_scale", (double) attackStrengthScale);
        Player self = (Player) (Object) this;
        return this.roadtoloop$applyProducedHurtDamage(
                target, level, source, damage, "player_sweep", baseDamage, self.getWeaponItem(), extra, original);
    }

    @WrapOperation(method = "stabAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean roadtoloop$produceStabDamage(
            Entity target, DamageSource source, float damage, Operation<Boolean> original,
            @Local(argsOnly = true) EquipmentSlot slot,
            @Local(argsOnly = true) float baseDamage) {
        Player self = (Player) (Object) this;
        if (!(self.level() instanceof ServerLevel level)) {
            return original.call(target, source, damage);
        }
        float scale = self.getAttackStrengthScale(0.5F);
        boolean cooldownApplied = !self.isUsingItem() || self.getUsedItemHand().asEquipmentSlot() != slot;
        Map<String, Object> extra = Map.of(
                "attack_strength_scale", (double) scale,
                "cooldown_applied", cooldownApplied);
        return this.roadtoloop$applyProducedDamage(
                target, level, source, damage, "player_stab", baseDamage, self.getItemBySlot(slot), extra, original);
    }

    private boolean roadtoloop$applyProducedDamage(
            Entity target, ServerLevel level, DamageSource source, float vanillaDamage,
            String kind, double baseDamage, ItemStack weapon, Map<String, Object> extraAttack,
            Operation<Boolean> original) {
        Float produced = DamageProduction.evaluateOrNull(
                target, level, source, vanillaDamage, kind, baseDamage, weapon, extraAttack);
        float applied = produced == null ? vanillaDamage : produced;
        DamageProduction.enterScripted(target, source);
        try {
            return original.call(target, source, applied);
        } finally {
            DamageProduction.exitScripted();
        }
    }

    private boolean roadtoloop$applyProducedHurtDamage(
            LivingEntity target, ServerLevel level, DamageSource source, float vanillaDamage,
            String kind, double baseDamage, ItemStack weapon, Map<String, Object> extraAttack,
            Operation<Boolean> original) {
        Float produced = DamageProduction.evaluateOrNull(
                target, level, source, vanillaDamage, kind, baseDamage, weapon, extraAttack);
        float applied = produced == null ? vanillaDamage : produced;
        DamageProduction.enterScripted(target, source);
        try {
            return original.call(target, level, source, applied);
        } finally {
            DamageProduction.exitScripted();
        }
    }
}
