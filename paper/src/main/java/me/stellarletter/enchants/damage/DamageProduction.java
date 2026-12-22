package me.stellarletter.enchants.damage;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 伤害产生阶段的脚本求值入口。攻击公式在各攻击计算处调用（带 kind 与公式输入），
 * hurtServer 入口对未被这些位置接管的伤害做兜底调用（kind = "other"）。
 * 运行错误会被记录并返回 null，让调用方回退到原版算出的值。
 */
public final class DamageProduction {
    private record ScriptedCall(Entity target, DamageSource source) {
    }

    /**
     * 当前线程正在执行的、已由攻击产生脚本算过的 hurt 调用。兜底入口只跳过同一目标与来源的调用，
     * 嵌套触发的其它伤害（例如反伤对不同目标的新伤害）仍会正常经过产生脚本。
     */
    private static final ThreadLocal<java.util.List<ScriptedCall>> SCRIPTED =
            ThreadLocal.withInitial(java.util.ArrayList::new);

    private DamageProduction() {
    }

    public static boolean isScripted(Entity target, DamageSource source) {
        for (ScriptedCall call : SCRIPTED.get()) {
            if (call.target == target && call.source == source) {
                return true;
            }
        }
        return false;
    }

    public static void enterScripted(Entity target, DamageSource source) {
        SCRIPTED.get().add(new ScriptedCall(target, source));
    }

    public static void exitScripted() {
        java.util.List<ScriptedCall> calls = SCRIPTED.get();
        if (!calls.isEmpty()) {
            calls.remove(calls.size() - 1);
        }
        if (calls.isEmpty()) {
            SCRIPTED.remove();
        }
    }

    /**
     * @param rawDamage 原版在该位置算出的伤害（回退值，也作为脚本的 raw_damage）
     * @param kind      产生位置种类（player_melee / player_sweep / player_stab / stab / mob_melee / arrow / trident / other）
     * @param baseDamage 该位置公式的初始伤害输入
     * @param weapon    本次攻击实际使用的武器物品（可空）
     * @param extraAttack 该种类额外的公式输入（写入 attack 字典）
     */
    public static @Nullable Float evaluateOrNull(
            Entity target,
            ServerLevel level,
            DamageSource source,
            float rawDamage,
            String kind,
            double baseDamage,
            @Nullable ItemStack weapon,
            Map<String, Object> extraAttack) {
        DamageScriptManager manager = DamageScriptManager.get();
        if (!manager.isActive(DamageScriptPhase.PRODUCTION)) {
            return null;
        }
        try {
            Map<String, Object> attack = new LinkedHashMap<>();
            attack.put("kind", kind);
            attack.put("base_damage", baseDamage);
            attack.putAll(extraAttack);
            Map<String, Object> variables = DamageScriptBindings.buildProduction(
                    target, level, source, rawDamage, weapon, attack);
            Map<String, DamageScriptFunction> functions = new HashMap<>();
            functions.put("enchant_damage", arguments -> {
                float value = numberArg(arguments, "enchant_damage");
                if (weapon == null || weapon.isEmpty()) {
                    // 与空手/没有武器物品的原版调用等价：没有附魔可以改伤。
                    return (double) value;
                }
                return (double) EnchantmentHelper.modifyDamage(level, weapon, target, source, value);
            });
            functions.put("item_attack_bonus", arguments -> {
                float value = numberArg(arguments, "item_attack_bonus");
                if (weapon == null || weapon.isEmpty()) {
                    // 空手使用的空气物品 getAttackDamageBonus 为 0。
                    return 0.0D;
                }
                return (double) weapon.getItem().getAttackDamageBonus(target, value, source);
            });
            return (float) manager.evaluateProduction(variables, functions);
        } catch (DamageScriptException e) {
            manager.recordRuntimeFailure(DamageScriptPhase.PRODUCTION, e);
            return null;
        } catch (RuntimeException e) {
            manager.recordRuntimeFailure(DamageScriptPhase.PRODUCTION, new DamageScriptException(
                    "伤害产生脚本执行异常：" + e.getClass().getSimpleName()
                            + (e.getMessage() == null ? "" : "：" + e.getMessage())));
            return null;
        }
    }

    private static float numberArg(java.util.List<Object> arguments, String function)
            throws DamageScriptException {
        if (arguments.size() != 1) {
            throw new DamageScriptException(function + " 需要 1 个数字参数");
        }
        if (!(arguments.get(0) instanceof Double number) || !Double.isFinite(number)) {
            throw new DamageScriptException(function + " 的参数必须是有限数字");
        }
        return number.floatValue();
    }
}
