package me.stellarletter.enchants.damage;

import java.util.List;

/** 脚本可调用的宿主函数（内置数学函数或原版结算辅助函数）。 */
@FunctionalInterface
public interface DamageScriptFunction {
    Object call(List<Object> arguments) throws DamageScriptException;
}
