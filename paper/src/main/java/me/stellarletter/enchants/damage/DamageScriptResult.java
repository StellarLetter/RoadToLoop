package me.stellarletter.enchants.damage;

/**
 * 脚本结算结果。
 *
 * @param finalDamage    最终扣除的生命值
 * @param absorbedDamage 从目标吸收护盾中扣除的数值（实际应用时会限制在当前护盾内）
 */
public record DamageScriptResult(double finalDamage, double absorbedDamage) {
}
