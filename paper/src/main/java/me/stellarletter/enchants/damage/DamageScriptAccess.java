package me.stellarletter.enchants.damage;

import net.minecraft.world.damagesource.DamageSource;

/**
 * 给脚本辅助函数使用的宿主访问接口。由 LivingEntity 的 mixin 用 @Invoker 实现，
 * Player 等子类会继承这些注入方法，因此玩家和非玩家目标可以共用同一套脚本调用逻辑。
 */
public interface DamageScriptAccess {
    float roadtoloop$damageAfterArmorAbsorb(DamageSource source, float damage);

    float roadtoloop$damageAfterMagicAbsorb(DamageSource source, float damage);

    void roadtoloop$hurtArmor(DamageSource source, float damage);

    float roadtoloop$autoSpinAttackDamage();
}
