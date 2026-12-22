package me.stellarletter.enchants.damage;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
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
        if (!DamageScriptManager.get().isActive(DamageScriptPhase.SETTLEMENT)) {
            return null;
        }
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
            functions.put("award_resistance_stats", arguments -> {
                if (arguments.size() != 2) {
                    throw new DamageScriptException("award_resistance_stats 需要 2 个数字参数：减伤前、减伤后");
                }
                float before = numberAt(arguments, 0, "award_resistance_stats");
                float after = numberAt(arguments, 1, "award_resistance_stats");
                awardResistanceStats(target, source, before, after);
                return null;
            });
            return DamageScriptManager.get().evaluate(variables, functions);
        } catch (DamageScriptException e) {
            DamageScriptManager.get().recordRuntimeFailure(DamageScriptPhase.SETTLEMENT, e);
            return null;
        } catch (RuntimeException e) {
            DamageScriptManager.get().recordRuntimeFailure(DamageScriptPhase.SETTLEMENT,
                    new DamageScriptException(
                            "伤害脚本执行异常：" + e.getClass().getSimpleName()
                                    + (e.getMessage() == null ? "" : "：" + e.getMessage())));
            return null;
        }
    }

    private static float numberArg(List<Object> arguments, String function) throws DamageScriptException {
        if (arguments.size() != 1) {
            throw new DamageScriptException(function + " 需要 1 个数字参数");
        }
        return numberAt(arguments, 0, function);
    }

    private static float numberAt(List<Object> arguments, int index, String function) throws DamageScriptException {
        if (!(arguments.get(index) instanceof Double number)) {
            throw new DamageScriptException(function + " 的参数必须是数字");
        }
        if (!Double.isFinite(number)) {
            throw new DamageScriptException(function + " 的参数必须是有限数字");
        }
        return number.floatValue();
    }

    /** 复现 getDamageAfterMagicAbsorb 的 DAMAGE_RESISTED / DAMAGE_DEALT_RESISTED 统计副作用。 */
    private static void awardResistanceStats(
            LivingEntity target, DamageSource source, float before, float after) {
        float resisted = before - after;
        if (resisted <= 0.0F || resisted >= 3.4028235E37F) {
            return;
        }
        if (target instanceof ServerPlayer player) {
            player.awardStat(Stats.DAMAGE_RESISTED, Math.round(resisted * 10.0F));
        } else if (source.getEntity() instanceof ServerPlayer attacker) {
            attacker.awardStat(Stats.DAMAGE_DEALT_RESISTED, Math.round(resisted * 10.0F));
        }
    }
}
