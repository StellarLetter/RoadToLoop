package me.stellarletter.enchants.paper;

import me.stellarletter.enchants.damage.DamageScriptBindings;
import me.stellarletter.enchants.damage.DamageScriptException;
import me.stellarletter.enchants.damage.DamageScriptFunction;
import me.stellarletter.enchants.damage.DamageScriptManager;
import me.stellarletter.enchants.damage.DamageScriptPhase;
import me.stellarletter.enchants.damage.DamageScriptResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Paper counterpart of the Fabric settlement mixin's {@code DamageScriptAccess}: evaluates the
 * settlement script and provides its vanilla helper functions without injecting into
 * {@code LivingEntity}. Paper 26.4 moved armor, resistance, enchantment protection and absorption
 * into {@link org.bukkit.event.entity.EntityDamageEvent}'s damage modifiers, so the helpers have
 * to reproduce the side effects that the paper-patched vanilla methods no longer perform.
 */
final class PaperDamageAccess {
    private static final Method DAMAGE_AFTER_ARMOR =
            findMethod("getDamageAfterArmorAbsorb", DamageSource.class, float.class);
    private static final Method DAMAGE_AFTER_MAGIC =
            findMethod("getDamageAfterMagicAbsorb", DamageSource.class, float.class);
    private static final Method HURT_ARMOR = findMethod("hurtArmor", DamageSource.class, float.class);
    private static final Field AUTO_SPIN_ATTACK_DAMAGE = findField("autoSpinAttackDmg");

    private PaperDamageAccess() {
    }

    /** Mirrors {@code DamageScriptSettlement.evaluateOrNull}; any failure falls back to vanilla. */
    static DamageScriptResult evaluateOrNull(
            LivingEntity target, ServerLevel level, DamageSource source, float damage) {
        DamageScriptManager manager = DamageScriptManager.get();
        if (!manager.isActive(DamageScriptPhase.SETTLEMENT)) {
            return null;
        }
        try {
            Map<String, Object> variables = DamageScriptBindings.build(target, level, source, damage);
            Map<String, DamageScriptFunction> functions = new HashMap<>();
            functions.put("vanilla_armor", arguments -> (double) damageAfterArmorAbsorb(
                    target, source, numberArg(arguments, "vanilla_armor")));
            functions.put("vanilla_magic", arguments -> (double) damageAfterMagicAbsorb(
                    target, source, numberArg(arguments, "vanilla_magic")));
            functions.put("vanilla_settle", arguments -> {
                float value = numberArg(arguments, "vanilla_settle");
                value = damageAfterArmorAbsorb(target, source, value);
                return (double) damageAfterMagicAbsorb(target, source, value);
            });
            functions.put("hurt_armor", arguments -> {
                float value = numberArg(arguments, "hurt_armor");
                // actuallyHurt damages armor itself (with the pre-armor damage) whenever the source
                // does not bypass armor, so only bypassing sources need the explicit durability hit.
                if (source.is(DamageTypeTags.BYPASSES_ARMOR)) {
                    hurtArmor(target, source, value);
                }
                return null;
            });
            functions.put("award_resistance_stats", arguments -> {
                if (arguments.size() != 2) {
                    throw new DamageScriptException(
                            "award_resistance_stats 需要 2 个数字参数：减伤前、减伤后");
                }
                awardResistanceStats(target, source,
                        numberAt(arguments, 0, "award_resistance_stats"),
                        numberAt(arguments, 1, "award_resistance_stats"));
                return null;
            });
            return manager.evaluate(variables, functions);
        } catch (DamageScriptException e) {
            manager.recordRuntimeFailure(DamageScriptPhase.SETTLEMENT, e);
            return null;
        } catch (RuntimeException e) {
            manager.recordRuntimeFailure(DamageScriptPhase.SETTLEMENT,
                    new DamageScriptException("伤害脚本执行异常：" + e.getClass().getSimpleName()
                            + (e.getMessage() == null ? "" : "：" + e.getMessage())));
            return null;
        }
    }

    /**
     * Paper's getDamageAfterArmorAbsorb no longer calls hurtArmor (actuallyHurt does that with the
     * pre-armor damage instead); the formula itself is unchanged.
     */
    private static float damageAfterArmorAbsorb(
            LivingEntity target, DamageSource source, float damage) throws DamageScriptException {
        return invokeFloat(DAMAGE_AFTER_ARMOR, "getDamageAfterArmorAbsorb", target, source, damage);
    }

    /**
     * Vanilla getDamageAfterMagicAbsorb applies resistance (and awards its stats) before
     * enchantment protection. Paper's method only handles the enchantment part and leaves
     * resistance to the event's RESISTANCE modifier, so the resistance step is done here.
     */
    private static float damageAfterMagicAbsorb(
            LivingEntity target, DamageSource source, float damage) throws DamageScriptException {
        if (source.is(DamageTypeTags.BYPASSES_EFFECTS)) {
            return damage;
        }
        float value = damage;
        if (target.hasEffect(MobEffects.RESISTANCE) && !source.is(DamageTypeTags.BYPASSES_RESISTANCE)) {
            int absorbValue = (target.getEffect(MobEffects.RESISTANCE).getAmplifier() + 1) * 5;
            int absorb = 25 - absorbValue;
            float before = value;
            value = Math.max(before * absorb / 25.0F, 0.0F);
            awardResistanceStats(target, source, before, value);
        }
        return invokeFloat(DAMAGE_AFTER_MAGIC, "getDamageAfterMagicAbsorb", target, source, value);
    }

    private static void hurtArmor(LivingEntity target, DamageSource source, float damage)
            throws DamageScriptException {
        if (HURT_ARMOR == null) {
            throw new DamageScriptException("当前服务端缺少原版结算方法 hurtArmor");
        }
        try {
            HURT_ARMOR.invoke(target, source, damage);
        } catch (InvocationTargetException e) {
            throw new DamageScriptException("原版结算方法 hurtArmor 执行失败：" + e.getCause());
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new DamageScriptException("无法调用原版结算方法 hurtArmor：" + e);
        }
    }

    /** Vanilla {@code LivingEntity#autoSpinAttackDmg}, read reflectively because it is protected. */
    static float autoSpinAttackDamage(LivingEntity entity) {
        try {
            if (AUTO_SPIN_ATTACK_DAMAGE != null) {
                return AUTO_SPIN_ATTACK_DAMAGE.getFloat(entity);
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // fall through to the attribute approximation
        }
        return (float) entity.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    /** Reproduces the DAMAGE_RESISTED / DAMAGE_DEALT_RESISTED stats of vanilla resistance. */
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

    private static float invokeFloat(
            Method method, String name, LivingEntity target, DamageSource source, float value)
            throws DamageScriptException {
        if (method == null) {
            throw new DamageScriptException("当前服务端缺少原版结算方法 " + name);
        }
        try {
            return (float) method.invoke(target, source, value);
        } catch (InvocationTargetException e) {
            throw new DamageScriptException("原版结算方法 " + name + " 执行失败：" + e.getCause());
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new DamageScriptException("无法调用原版结算方法 " + name + "：" + e);
        }
    }

    private static float numberArg(List<Object> arguments, String function) throws DamageScriptException {
        if (arguments.size() != 1) {
            throw new DamageScriptException(function + " 需要 1 个数字参数");
        }
        return numberAt(arguments, 0, function);
    }

    private static float numberAt(List<Object> arguments, int index, String function)
            throws DamageScriptException {
        if (!(arguments.get(index) instanceof Double number)) {
            throw new DamageScriptException(function + " 的参数必须是数字");
        }
        if (!Double.isFinite(number)) {
            throw new DamageScriptException(function + " 的参数必须是有限数字");
        }
        return number.floatValue();
    }

    private static Method findMethod(String name, Class<?>... parameters) {
        try {
            Method method = LivingEntity.class.getDeclaredMethod(name, parameters);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static Field findField(String name) {
        try {
            Field field = LivingEntity.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
