package me.stellarletter.enchants.damage;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 一次伤害事件的脚本求值入口；运行错误会被记录并返回 null，让调用方回退到原版。 */
public final class DamageScriptSettlement {
    private DamageScriptSettlement() {
    }

    public static DamageScriptResult evaluateOrNull(
            LivingEntity target, ServerLevel level, DamageSource source, float damage) {
        try {
            DamageScriptAccess access = (DamageScriptAccess) target;
            Map<String, Object> variables = DamageScriptBindings.build(target, level, source, damage);
            Map<String, DamageScriptFunction> functions = new HashMap<>();
            functions.put("vanilla_armor", arguments -> (double) access.roadtoloop$damageAfterArmorAbsorb(
                    source, numberArg(arguments, "vanilla_armor")));
            functions.put("vanilla_magic", arguments -> (double) access.roadtoloop$damageAfterMagicAbsorb(
                    source, numberArg(arguments, "vanilla_magic")));
            functions.put("vanilla_settle", arguments -> {
                float value = numberArg(arguments, "vanilla_settle");
                value = access.roadtoloop$damageAfterArmorAbsorb(source, value);
                return (double) access.roadtoloop$damageAfterMagicAbsorb(source, value);
            });
            functions.put("hurt_armor", arguments -> {
                access.roadtoloop$hurtArmor(source, numberArg(arguments, "hurt_armor"));
                return null;
            });
            return DamageScriptManager.get().evaluate(variables, functions);
        } catch (DamageScriptException e) {
            DamageScriptManager.get().recordRuntimeFailure(e);
            return null;
        } catch (RuntimeException e) {
            DamageScriptManager.get().recordRuntimeFailure(new DamageScriptException(
                    "伤害脚本执行异常：" + e.getClass().getSimpleName()
                            + (e.getMessage() == null ? "" : "：" + e.getMessage())));
            return null;
        }
    }

    private static float numberArg(List<Object> arguments, String function) throws DamageScriptException {
        if (arguments.size() != 1) {
            throw new DamageScriptException(function + " 需要 1 个数字参数");
        }
        if (!(arguments.get(0) instanceof Double number)) {
            throw new DamageScriptException(function + " 的参数必须是数字");
        }
        if (!Double.isFinite(number)) {
            throw new DamageScriptException(function + " 的参数必须是有限数字");
        }
        return number.floatValue();
    }
}
