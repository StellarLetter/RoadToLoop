package me.stellarletter.enchants.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.stellarletter.enchants.damage.DamageProduction;
import me.stellarletter.enchants.damage.DamageScriptManager;
import me.stellarletter.enchants.damage.DamageScriptPhase;
import me.stellarletter.enchants.enchant.HomingHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {
    @Shadow
    private double baseDamage;

    @Inject(method = "tick", at = @At("HEAD"))
    private void roadtoloop$applyHoming(CallbackInfo ci) {
        HomingHandler.onArrowTick((AbstractArrow) (Object) this);
    }

    /** 箭的伤害产生入口（AbstractArrow#onHitEntity）。 */
    @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean roadtoloop$produceArrowDamage(
            Entity target, DamageSource source, float damage, Operation<Boolean> original) {
        AbstractArrow self = (AbstractArrow) (Object) this;
        if (!(self.level() instanceof ServerLevel level)) {
            return original.call(target, source, damage);
        }
        float speed = (float) self.getDeltaMovement().length();
        boolean critArrow = self.isCritArrow();
        ItemStack weapon = self.getWeaponItem();
        double critBonus = 0.0D;
        if (critArrow && DamageScriptManager.get().isActive(DamageScriptPhase.PRODUCTION)) {
            // 原版暴击箭会额外加 random.nextInt(damage / 2 + 2)，这里还原出这次实际加了多少。
            double preCritBase = this.baseDamage;
            if (weapon != null) {
                preCritBase = EnchantmentHelper.modifyDamage(level, weapon, target, source, (float) preCritBase);
            }
            int preCrit = Mth.ceil(Math.clamp(speed * preCritBase, 0.0D, 2.147483647E9D));
            critBonus = Math.max(0, (int) damage - preCrit);
        }
        Map<String, Object> extra = Map.of(
                "projectile_speed", (double) speed,
                "crit_arrow", critArrow,
                "crit_bonus", critBonus);
        Float produced = DamageProduction.evaluateOrNull(
                target, level, source, damage, "arrow", this.baseDamage, weapon, extra);
        float applied = produced == null ? damage : produced;
        DamageProduction.enterScripted(target, source);
        try {
            return original.call(target, source, applied);
        } finally {
            DamageProduction.exitScripted();
        }
    }
}
