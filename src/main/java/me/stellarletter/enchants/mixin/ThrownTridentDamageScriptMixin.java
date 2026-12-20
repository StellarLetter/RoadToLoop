package me.stellarletter.enchants.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.stellarletter.enchants.damage.DamageProduction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

/** 三叉戟（ThrownTrident#onHitEntity）的伤害产生入口。 */
@Mixin(ThrownTrident.class)
public abstract class ThrownTridentDamageScriptMixin {
    @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean roadtoloop$produceTridentDamage(
            Entity target, DamageSource source, float damage, Operation<Boolean> original) {
        ThrownTrident self = (ThrownTrident) (Object) this;
        if (!(self.level() instanceof ServerLevel level)) {
            return original.call(target, source, damage);
        }
        Float produced = DamageProduction.evaluateOrNull(
                target, level, source, damage, "trident", 8.0D, self.getWeaponItem(), Map.of());
        float applied = produced == null ? damage : produced;
        DamageProduction.enterScripted(target, source);
        try {
            return original.call(target, source, applied);
        } finally {
            DamageProduction.exitScripted();
        }
    }
}
