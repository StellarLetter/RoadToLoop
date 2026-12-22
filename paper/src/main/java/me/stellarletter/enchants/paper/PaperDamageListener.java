package me.stellarletter.enchants.paper;

import com.destroystokyo.paper.event.player.PlayerAttackEntityCooldownResetEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import me.stellarletter.enchants.damage.DamageProduction;
import me.stellarletter.enchants.damage.DamageScriptManager;
import me.stellarletter.enchants.damage.DamageScriptPhase;
import me.stellarletter.enchants.damage.DamageScriptResult;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.damage.CraftDamageSource;
import org.bukkit.craftbukkit.entity.CraftLivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * 伤害产生 + 伤害结算脚本的 Paper 实现。
 *
 * <p>26.4 的 Paper 把原版 {@code LivingEntity#actuallyHurt} 搬进了
 * {@link EntityDamageEvent} 的 DamageModifier 阶段：事件在 hurtServer 完成无敌、火免、盾牌、
 * 冷却等检查之后、扣血之前触发，{@code getFinalDamage()} 是最终扣血量。因此：</p>
 * <ul>
 *   <li><b>结算</b>：在事件里求值结算脚本，把 {@code final_damage}/{@code absorbed_damage} 写回
 *       事件（替换护甲/抗性/附魔/吸收阶段），随后由原版 actuallyHurt 完成扣血、吸收、统计与死亡等
 *       后置行为。</li>
 *   <li><b>产生</b>：在同一个事件里按来源分类攻击种类、求值产生脚本，并用 {@link
 *       EntityDamageEvent#setDamage(double)} 替换基础伤害，让原版重新按新伤害计算各阶段。</li>
 *   <li>未被七种攻击位置接管的伤害以 kind = "other" 求值。</li>
 * </ul>
 *
 * <p>与 Fabric mixin 的已知差异：事件钩子拿不到 hurtServer 入口之前的时机（被冷却吞掉、被无敌/
 * 火免挡掉的伤害不会触发事件），攻击种类靠事件来源与 Player 攻击上下文推断，护甲耐久由 Paper 的
 * actuallyHurt 自动按护甲前伤害扣减（自定义脚本跳过 hurt_armor 时无法阻止）等。</p>
 */
public final class PaperDamageListener implements Listener {
    private final RoadToLoopPlugin plugin;

    /**
     * 每个玩家最近一次 Player#attack / Player#stabAttack 的攻击上下文。Paper 在这两处入口
     * 触发 PrePlayerAttackEntityEvent，此时攻击蓄力尚未被 onAttack() 清零；伤害事件发生时已
     * 无从直接查询原始蓄力，只能在这里捕获。Player#attack 会在造成伤害前触发
     * PlayerAttackEntityCooldownResetEvent（onAttack），stabAttack 不会，因此该信号可以区分
     * 近战与突刺。
     */
    private final Map<UUID, AttackContext> attacks = new HashMap<>();

    public PaperDamageListener(RoadToLoopPlugin plugin) {
        this.plugin = plugin;
    }

    private static final class AttackContext {
        final float strengthScale;
        final int targetId;
        final int tick;
        final int parentId;
        boolean cooldownReset;
        boolean consumed;

        AttackContext(float strengthScale, int targetId, int parentId, int tick) {
            this.strengthScale = strengthScale;
            this.targetId = targetId;
            this.parentId = parentId;
            this.tick = tick;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPrePlayerAttack(PrePlayerAttackEntityEvent event) {
        if (!event.willAttack() || event.getAttacked() == null) {
            return;
        }
        org.bukkit.entity.Player bukkitPlayer = event.getPlayer();
        Player player = ((org.bukkit.craftbukkit.entity.CraftPlayer) bukkitPlayer).getHandle();
        Entity attacked = ((org.bukkit.craftbukkit.entity.CraftEntity) event.getAttacked()).getHandle();
        // 末影龙部件受到的伤害会转到父实体，事件的目标实体是龙本体。
        int parentId = attacked instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragonPart part
                ? part.parentMob.getId()
                : -1;
        attacks.put(bukkitPlayer.getUniqueId(), new AttackContext(
                player.getAttackStrengthScale(0.5F),
                attacked.getId(),
                parentId,
                Bukkit.getCurrentTick()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    @SuppressWarnings("removal")
    public void onAttackCooldownReset(PlayerAttackEntityCooldownResetEvent event) {
        if (event.getAttackedEntity() == null) {
            return;
        }
        AttackContext context = attacks.get(event.getPlayer().getUniqueId());
        if (context != null && context.targetId == event.getAttackedEntity().getEntityId()) {
            context.cooldownReset = true;
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        attacks.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof CraftLivingEntity craftTarget)
                || !(event.getDamageSource() instanceof CraftDamageSource craftSource)) {
            return;
        }
        LivingEntity target = craftTarget.getHandle();
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        DamageSource source = craftSource.getHandle();
        try {
            DamageScriptManager manager = DamageScriptManager.get();
            if (manager.isActive(DamageScriptPhase.PRODUCTION)) {
                applyProduction(event, target, level, source);
            }
            if (manager.isActive(DamageScriptPhase.SETTLEMENT)) {
                // 护甲/抗性/附魔/吸收阶段之前、原版 actuallyHurt 会收到的伤害值。
                float rawDamage = preArmorDamage(event);
                DamageScriptResult result = PaperDamageAccess.evaluateOrNull(target, level, source, rawDamage);
                if (result != null) {
                    applySettlement(event, target, result);
                }
            }
        } catch (Throwable t) {
            // 脚本或反射失败时保留原版伤害，绝不让异常冒到服务端 tick。
            plugin.getLogger().log(Level.WARNING,
                    "roadtoloop damage script hook failed; leaving vanilla damage unchanged", t);
        }
    }

    /** BASE + 原版在护甲之前应用的各阶段修正，即 Fabric 结算脚本的 raw_damage。 */
    private static float preArmorDamage(EntityDamageEvent event) {
        return (float) (event.getDamage(DamageModifier.BASE)
                + event.getDamage(DamageModifier.INVULNERABILITY_REDUCTION)
                + event.getDamage(DamageModifier.FREEZING)
                + event.getDamage(DamageModifier.HARD_HAT)
                + event.getDamage(DamageModifier.BLOCKING));
    }

    /**
     * 结算脚本的输出写回事件：最终扣血 = final_damage，吸收盾消耗 = absorbed_damage。
     * 保留 BASE 与护甲前各阶段（Paper 的 actuallyHurt 用它们扣护甲/头盔耐久），把护甲、抗性
     * 阶段清零（避免与脚本的 hurt_armor / award_resistance_stats 重复），剩余值放入 MAGIC 阶段。
     */
    private static void applySettlement(EntityDamageEvent event, LivingEntity target, DamageScriptResult result) {
        double finalDamage = result.finalDamage();
        double absorbed = event.isApplicable(DamageModifier.ABSORPTION)
                ? Math.min(result.absorbedDamage(), (double) target.getAbsorptionAmount())
                : 0.0D;
        if (event.isApplicable(DamageModifier.ABSORPTION)) {
            event.setDamage(DamageModifier.ABSORPTION, -absorbed);
        }
        if (event.isApplicable(DamageModifier.ARMOR)) {
            event.setDamage(DamageModifier.ARMOR, 0.0D);
        }
        if (event.isApplicable(DamageModifier.RESISTANCE)) {
            event.setDamage(DamageModifier.RESISTANCE, 0.0D);
        }
        double nonAbsorption = 0.0D;
        for (DamageModifier modifier : DamageModifier.values()) {
            if (modifier != DamageModifier.ABSORPTION) {
                nonAbsorption += event.getDamage(modifier);
            }
        }
        double adjustment = finalDamage + absorbed - nonAbsorption;
        if (event.isApplicable(DamageModifier.MAGIC)) {
            event.setDamage(DamageModifier.MAGIC, event.getDamage(DamageModifier.MAGIC) + adjustment);
        } else {
            event.setDamage(DamageModifier.BASE, event.getDamage(DamageModifier.BASE) + adjustment);
        }
    }

    private void applyProduction(EntityDamageEvent event, LivingEntity target, ServerLevel level, DamageSource source) {
        float rawDamage = (float) event.getDamage();
        // 玩家目标的难度缩放发生在 Player#hurtServer 里、事件之前；Fabric 的产生脚本在缩放之前运行。
        boolean difficultyScaled = target instanceof Player && source.scalesWithDifficulty();
        float productionRaw = difficultyScaled ? unscaleDifficulty(level, rawDamage) : rawDamage;
        Entity direct = source.getDirectEntity();
        Entity causing = source.getEntity();
        int tick = Bukkit.getCurrentTick();

        String kind = null;
        double baseDamage = rawDamage;
        ItemStack weapon = source.getWeaponItem();
        Map<String, Object> extra = new HashMap<>();

        if (direct instanceof ThrownTrident trident) {
            kind = "trident";
            baseDamage = 8.0D;
            weapon = trident.getWeaponItem();
        } else if (direct instanceof AbstractArrow arrow) {
            kind = "arrow";
            baseDamage = arrow.baseDamage;
            weapon = arrow.getWeaponItem();
            float speed = (float) arrow.getDeltaMovement().length();
            boolean critArrow = arrow.isCritArrow();
            double critBonus = 0.0D;
            if (critArrow) {
                // 与原版一样：暴击箭的随机加成 = 最终伤害 - 暴击前的伤害。
                double preCritBase = arrow.baseDamage;
                if (weapon != null) {
                    preCritBase = EnchantmentHelper.modifyDamage(level, weapon, target, source, (float) preCritBase);
                }
                int preCrit = Mth.ceil(Math.clamp(speed * preCritBase, 0.0D, 2.147483647E9D));
                critBonus = Math.max(0, (int) productionRaw - preCrit);
            }
            extra.put("projectile_speed", (double) speed);
            extra.put("crit_arrow", critArrow);
            extra.put("crit_bonus", critBonus);
        } else if (causing instanceof Player player && event.getCause() == DamageCause.ENTITY_ATTACK) {
            AttackContext context = contextFor(player, tick);
            if (context != null && matchesTarget(context, target) && !context.consumed) {
                context.consumed = true;
                if (context.cooldownReset) {
                    kind = "player_melee";
                    weapon = player.getWeaponItem();
                    baseDamage = player.isAutoSpinAttack()
                            ? PaperDamageAccess.autoSpinAttackDamage(player)
                            : (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
                    extra.put("attack_strength_scale", (double) context.strengthScale);
                    extra.put("critical", source.isCritical());
                } else {
                    kind = "player_stab";
                    ItemStack used = player.isUsingItem() ? player.getUseItem() : null;
                    boolean usingWeapon = matchesDamageType(used, player, source);
                    weapon = usingWeapon ? used : player.getWeaponItem();
                    baseDamage = playerStabBaseDamage(player, target, weapon, usingWeapon);
                    extra.put("attack_strength_scale", (double) context.strengthScale);
                    extra.put("cooldown_applied", !usingWeapon);
                }
            }
        } else if (causing instanceof Player player && event.getCause() == DamageCause.ENTITY_SWEEP_ATTACK) {
            AttackContext context = contextFor(player, tick);
            if (context != null) {
                kind = "player_sweep";
                weapon = player.getWeaponItem();
                baseDamage = playerSweepBaseDamage(player, target, source, weapon, context.strengthScale);
                extra.put("attack_strength_scale", (double) context.strengthScale);
            }
        } else if (source.is(DamageTypes.SPEAR) && !(causing instanceof Player)
                && causing instanceof LivingEntity attacker
                && attacker.isUsingItem()
                && matchesDamageType(attacker.getUseItem(), attacker, source)) {
            // 非玩家实体只有通过 KineticWeapon 的使用中突刺才会走 LivingEntity#stabAttack；
            // 普通 doHurtTarget 近战即便拿着长矛也属于 mob_melee。
            kind = "stab";
            weapon = stabWeapon(attacker, source);
            baseDamage = stabBaseDamage(attacker, target, weapon);
        } else if (causing instanceof Mob mob && event.getCause() == DamageCause.ENTITY_ATTACK) {
            kind = "mob_melee";
            weapon = mob.getWeaponItem();
            baseDamage = mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
        }

        if (kind == null) {
            kind = "other";
            baseDamage = productionRaw;
            weapon = source.getWeaponItem();
            extra = Map.of();
        }

        Float produced = DamageProduction.evaluateOrNull(
                target, level, source, productionRaw, kind, baseDamage, weapon, extra);
        if (produced != null) {
            // 单参数 setDamage 会按原版各阶段的函数关系重算修正值，等价于 hurtServer 收到新伤害。
            event.setDamage(difficultyScaled ? scaleDifficulty(level, produced) : produced);
        }
    }

    /** 撤销 Player#hurtServer 的难度缩放，让产生脚本看到缩放前的伤害。 */
    private static float unscaleDifficulty(ServerLevel level, float damage) {
        if (level.getDifficulty() == Difficulty.EASY) {
            return damage <= 2.0F ? damage : (damage - 1.0F) * 2.0F;
        }
        if (level.getDifficulty() == Difficulty.HARD) {
            return damage * 2.0F / 3.0F;
        }
        return damage;
    }

    /** 与 Player#hurtServer 相同的难度缩放；产生脚本的输出要再次经过它。 */
    private static float scaleDifficulty(ServerLevel level, float damage) {
        if (level.getDifficulty() == Difficulty.EASY) {
            return Math.min(damage / 2.0F + 1.0F, damage);
        }
        if (level.getDifficulty() == Difficulty.HARD) {
            return damage * 3.0F / 2.0F;
        }
        return damage;
    }

    private static boolean matchesTarget(AttackContext context, LivingEntity target) {
        return context.targetId == target.getId() || context.parentId == target.getId();
    }

    private AttackContext contextFor(Player player, int tick) {
        AttackContext context = attacks.get(player.getUUID());
        if (context == null) {
            return null;
        }
        // 攻击与其伤害在同一个调用栈（同一 tick）里发生，过期上下文不再使用。
        if (context.tick != tick) {
            attacks.remove(player.getUUID(), context);
            return null;
        }
        return context;
    }

    /** 箭 / 突刺使用的武器：优先选择与实际伤害类型一致的主手物品，其次使用中的物品或副手。 */
    private static ItemStack stabWeapon(LivingEntity attacker, DamageSource source) {
        ItemStack mainhand = attacker.getWeaponItem();
        if (matchesDamageType(mainhand, attacker, source)) {
            return mainhand;
        }
        ItemStack used = attacker.isUsingItem() ? attacker.getUseItem() : null;
        if (matchesDamageType(used, attacker, source)) {
            return used;
        }
        ItemStack offhand = attacker.getOffhandItem();
        if (matchesDamageType(offhand, attacker, source)) {
            return offhand;
        }
        return mainhand;
    }

    private static boolean matchesDamageType(ItemStack stack, LivingEntity attacker, DamageSource source) {
        return stack != null && !stack.isEmpty()
                && stack.getDamageSource(attacker).type() == source.type();
    }

    /** Player#stabAttack 的 baseDamage：PiercingWeapon 用攻击力属性，KineticWeapon 加相对速度加成。 */
    private static double playerStabBaseDamage(
            Player player, LivingEntity target, ItemStack weapon, boolean usingWeapon) {
        if (usingWeapon) {
            KineticWeapon kinetic = weapon.get(DataComponents.KINETIC_WEAPON);
            if (kinetic != null) {
                return (float) player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE)
                        + Mth.floor(relativeSpeed(player, target) * kinetic.damageMultiplier());
            }
        }
        return (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    /** 非玩家 LivingEntity#stabAttack 的 baseDamage（目前只会从 KineticWeapon 进入）。 */
    private static double stabBaseDamage(LivingEntity attacker, LivingEntity target, ItemStack weapon) {
        KineticWeapon kinetic = weapon == null ? null : weapon.get(DataComponents.KINETIC_WEAPON);
        if (kinetic != null) {
            return (float) attacker.getAttributeBaseValue(Attributes.ATTACK_DAMAGE)
                    + Mth.floor(relativeSpeed(attacker, target) * kinetic.damageMultiplier());
        }
        return (float) attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    /** 与 KineticWeapon#damageEntities 相同的相对速度投影。 */
    private static double relativeSpeed(LivingEntity attacker, Entity target) {
        Vec3 look = attacker.getLookAngle();
        double attackerSpeed = look.dot(KineticWeapon.getMotion(attacker));
        double targetSpeed = look.dot(KineticWeapon.getMotion(target));
        return Math.max(0.0D, attackerSpeed - targetSpeed);
    }

    /**
     * Player#attack 中传给 doSweepAttack 的 baseDamage：攻击力 × 蓄力系数 + 物品攻击加成。
     * 蓄力系数来自 PrePlayerAttackEntityEvent 捕获的值（攻击后 onAttack 已清零 ticker）。
     */
    private static double playerSweepBaseDamage(
            Player player, LivingEntity target, DamageSource source, ItemStack weapon, float strengthScale) {
        float base = player.isAutoSpinAttack()
                ? PaperDamageAccess.autoSpinAttackDamage(player)
                : (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float scaled = base * (0.2F + strengthScale * strengthScale * 0.8F);
        return scaled + weapon.getItem().getAttackDamageBonus(target, scaled, source);
    }
}
