package me.stellarletter.enchants.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.stellarletter.enchants.damage.DamageProduction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

/**
 * 生物近战（Mob#doHurtTarget）的伤害产生入口。覆写 doHurtTarget 并调用 super 的生物会经过这里；
 * 直接调用 hurtServer 的自定义攻击由 hurtServer 入口的兜底（kind = "other"）覆盖。
 */
@Mixin(Mob.class)
public abstract class MobDamageScriptMixin {
    @WrapOperation(method = "doHurtTarget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean roadtoloop$produceMobMeleeDamage(
            Entity target, ServerLevel level, DamageSource source, float damage, Operation<Boolean> original) {
        Mob self = (Mob) (Object) this;
        float baseDamage = (float) self.getAttributeValue(Attributes.ATTACK_DAMAGE);
        Float produced = DamageProduction.evaluateOrNull(
                target, level, source, damage, "mob_melee", baseDamage, self.getWeaponItem(), Map.of());
        float applied = produced == null ? damage : produced;
        DamageProduction.enterScripted(target, source);
        try {
            return original.call(target, level, source, applied);
        } finally {
            DamageProduction.exitScripted();
        }
    }
}
