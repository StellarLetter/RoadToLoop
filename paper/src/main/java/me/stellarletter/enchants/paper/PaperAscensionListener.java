package me.stellarletter.enchants.paper;

import com.destroystokyo.paper.event.player.PlayerAttackEntityCooldownResetEvent;
import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import com.destroystokyo.paper.event.server.ServerTickStartEvent;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.ascension.AscensionRules;
import me.stellarletter.enchants.enchant.EnchantmentUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.damage.CraftDamageSource;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftLivingEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Vector;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Paper 平台上的升格附魔行为：穿透、火焰附加、火矢、击退、冲击、耐久、快速装填、
 * 横扫之刃范围以及力量箭矢的基伤补偿。伤害数值本身在伤害产生/结算脚本中。
 */
public final class PaperAscensionListener implements Listener {
    private static final ResourceKey<DamageType> BURNING = damageType("burning");
    private static final ResourceKey<DamageType> SEARING = damageType("searing");
    private static final Method SET_PIERCE_LEVEL = findPierceLevelSetter();

    private final RoadToLoopPlugin plugin;
    private final PaperAscensionBurn burn = new PaperAscensionBurn();
    private final Map<UUID, SweepContext> sweepAttacks = new HashMap<>();
    private final Set<LivingEntity> expandedTargets =
            Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<UUID> quickChargeDelayed = new HashSet<>();

    public PaperAscensionListener(RoadToLoopPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getProjectile() instanceof CraftEntity craftProjectile)
                || !(craftProjectile.getHandle() instanceof AbstractArrow arrow)
                || !(event.getEntity() instanceof CraftLivingEntity craftShooter)) {
            return;
        }
        LivingEntity shooter = craftShooter.getHandle();
        if (!(shooter.level() instanceof ServerLevel level)) {
            return;
        }
        org.bukkit.inventory.ItemStack bow = event.getBow();
        if (bow == null) {
            return;
        }
        ItemStack weapon = CraftItemStack.asNMSCopy(bow);

        int power = EnchantmentUtil.level(level, weapon, Enchantments.POWER);
        if (AscensionRules.isCustomPowerLevel(power)) {
            // 扣除原版力量加成，让伤害产生脚本按“无力量伤害”再乘自定义倍率。
            arrow.setBaseDamage(arrow.baseDamage - AscensionRules.vanillaPowerBonus(power));
        }

        int piercing = EnchantmentUtil.level(level, weapon, Enchantments.PIERCING);
        if (piercing >= 5 && piercing <= 7) {
            setPierceLevel(arrow, (byte) AscensionRules.piercingLevel(piercing));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof CraftLivingEntity craftTarget)
                || !(event.getDamageSource() instanceof CraftDamageSource craftSource)) {
            return;
        }
        LivingEntity target = craftTarget.getHandle();
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        DamageSource source = craftSource.getHandle();
        if (source.is(BURNING) || source.is(SEARING)) {
            return;
        }

        applyWeaponIgnition(target, source, level);
        expandSweepBox(event, target, level);
    }

    private void applyWeaponIgnition(LivingEntity target, DamageSource source, ServerLevel level) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof AbstractArrow arrow) {
            if (!arrow.isOnFire()) {
                return;
            }
            ItemStack weapon = arrow.getWeaponItem();
            if (weapon == null) {
                return;
            }
            int flame = EnchantmentUtil.level(level, weapon, Enchantments.FLAME);
            AscensionRules.Burn burnSpec = AscensionRules.flameBurn(flame);
            if (burnSpec == null) {
                return;
            }
            Entity owner = arrow.getOwner();
            burn.start(target, owner instanceof LivingEntity livingOwner ? livingOwner : null, burnSpec);
            return;
        }
        if (source.isDirect() && direct instanceof LivingEntity attacker) {
            int fireAspect = EnchantmentUtil.level(level, attacker.getWeaponItem(), Enchantments.FIRE_ASPECT);
            AscensionRules.Burn burnSpec = AscensionRules.fireAspectBurn(fireAspect);
            if (burnSpec != null) {
                burn.start(target, attacker, burnSpec);
            }
        }
    }

    private void expandSweepBox(EntityDamageByEntityEvent event, LivingEntity target, ServerLevel level) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK
                || !(event.getDamager() instanceof Player bukkitPlayer)) {
            return;
        }
        SweepContext context = sweepAttacks.get(bukkitPlayer.getUniqueId());
        int tick = Bukkit.getCurrentTick();
        if (context == null || context.tick != tick || context.consumed) {
            if (context != null && context.tick != tick) {
                sweepAttacks.remove(bukkitPlayer.getUniqueId(), context);
            }
            return;
        }
        if (target.getId() != context.targetId && context.parentId != target.getId()) {
            return;
        }
        context.consumed = true;
        if (!context.cooldownReset) {
            return;
        }
        ServerPlayer player = ((CraftPlayer) bukkitPlayer).getHandle();
        if (event.isCritical() || !context.fullStrength || !player.onGround() || player.isSprinting()) {
            return;
        }
        ItemStack weapon = player.getMainHandItem();
        if (!weapon.is(ItemTags.SWORDS)) {
            return;
        }
        int sweeping = EnchantmentUtil.level(level, weapon, Enchantments.SWEEPING_EDGE);
        double[] expansion = AscensionRules.sweepingExpansion(sweeping);
        if (expansion[0] == 0.0D && expansion[1] == 0.0D && expansion[2] == 0.0D) {
            return;
        }
        double maxSpeed = player.getSpeed() * 2.5D;
        if (player.getKnownMovement().horizontalDistanceSqr() >= Mth.square(maxSpeed)) {
            return;
        }
        if (!expandedTargets.add(target)) {
            return;
        }
        target.setBoundingBox(target.getBoundingBox().inflate(expansion[0], expansion[1], expansion[2]));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPrePlayerAttack(PrePlayerAttackEntityEvent event) {
        if (!event.willAttack() || event.getAttacked() == null) {
            return;
        }
        net.minecraft.world.entity.player.Player player = ((CraftPlayer) event.getPlayer()).getHandle();
        Entity attacked = ((CraftEntity) event.getAttacked()).getHandle();
        int parentId = attacked instanceof EnderDragonPart part ? part.parentMob.getId() : -1;
        sweepAttacks.put(event.getPlayer().getUniqueId(), new SweepContext(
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
        SweepContext context = sweepAttacks.get(event.getPlayer().getUniqueId());
        if (context != null && context.targetId == event.getAttackedEntity().getEntityId()) {
            context.cooldownReset = true;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPaperKnockback(EntityPushedByEntityAttackEvent event) {
        if (!(event.getEntity() instanceof CraftLivingEntity craftTarget)
                || !(event.getPushedBy() instanceof CraftEntity craftPushedBy)) {
            return;
        }
        LivingEntity target = craftTarget.getHandle();
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        io.papermc.paper.event.entity.EntityKnockbackEvent.Cause cause = event.getCause();
        if (cause == io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.ENTITY_ATTACK) {
            if (!(event instanceof com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent byEntity)
                    || !(craftPushedBy.getHandle() instanceof LivingEntity attacker)) {
                return;
            }
            int knockback = EnchantmentUtil.level(level, attacker.getWeaponItem(), Enchantments.KNOCKBACK);
            double[] distances = AscensionRules.knockbackDistances(knockback);
            if (distances == null) {
                return;
            }
            double resistance = resistance(target);
            double baseStabStrength = 0.4D * (1.0D - resistance);
            if (Math.abs(byEntity.getKnockbackStrength() - baseStabStrength) < 1.0E-4D) {
                // 突刺的基础 0.4 击退；真正的附魔击退是紧随其后的另一次事件。
                return;
            }
            applyMeleeKnockback(event, target, attacker, distances, resistance);
            return;
        }
        if (cause == io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.PUSH
                && craftPushedBy.getHandle() instanceof AbstractArrow arrow) {
            ItemStack weapon = arrow.getWeaponItem();
            if (weapon == null) {
                return;
            }
            int punch = EnchantmentUtil.level(level, weapon, Enchantments.PUNCH);
            double[] distances = AscensionRules.punchDistances(punch);
            if (distances == null) {
                return;
            }
            applyArrowKnockback(event, target, event.getKnockback(), arrow.getDeltaMovement(),
                    distances, resistance(target));
        }
    }

    private static void applyMeleeKnockback(
            EntityPushedByEntityAttackEvent event,
            LivingEntity target,
            LivingEntity attacker,
            double[] distances,
            double resistance) {
        double yaw = Math.toRadians(attacker.getYRot());
        double[] direction = {Math.sin(yaw), -Math.cos(yaw)};
        applyKnockbackDelta(event, target, direction, distances, resistance);
    }

    private static void applyArrowKnockback(
            EntityPushedByEntityAttackEvent event,
            LivingEntity target,
            Vector directionVector,
            Vec3 arrowMotion,
            double[] distances,
            double resistance) {
        applyKnockbackDelta(event, target, horizontalDirection(directionVector, arrowMotion),
                distances, resistance);
    }

    private static void applyKnockbackDelta(
            EntityPushedByEntityAttackEvent event,
            LivingEntity target,
            double[] direction,
            double[] distances,
            double resistance) {
        double[] velocity = AscensionRules.knockbackVelocity(distances[0], distances[1]);
        double factor = 1.0D - resistance;
        double vx = direction[0] * velocity[0] * factor;
        double vz = direction[1] * velocity[0] * factor;
        double vy = velocity[1] * factor;
        Vec3 old = target.getDeltaMovement();
        event.setKnockback(new Vector(vx - old.x, vy - old.y, vz - old.z));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        ServerPlayer player = ((CraftPlayer) event.getPlayer()).getHandle();
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack stack = event.getItem() instanceof CraftItemStack craft && craft.handle != null
                ? craft.handle
                : CraftItemStack.asNMSCopy(event.getItem());
        int unbreaking = EnchantmentUtil.level(level, stack, Enchantments.UNBREAKING);
        if (unbreaking != 4 && unbreaking != 5) {
            return;
        }
        int original = event.getOriginalDamage();
        if (original <= 0) {
            return;
        }
        double chance = AscensionRules.unbreakingConsumeChance(
                stack.is(ItemTags.ARMOR_ENCHANTABLE), unbreaking);
        int damage = 0;
        for (int i = 0; i < original; i++) {
            if (player.getRandom().nextFloat() < chance) {
                damage++;
            }
        }
        event.setDamage(damage);
    }

    @EventHandler
    public void onTickStart(ServerTickStartEvent event) {
        for (Player bukkitPlayer : Bukkit.getOnlinePlayers()) {
            ServerPlayer player = ((CraftPlayer) bukkitPlayer).getHandle();
            UUID uuid = bukkitPlayer.getUniqueId();
            ItemStack using = player.getUseItem();
            if (!player.isUsingItem()
                    || using.isEmpty()
                    || !(using.getItem() instanceof CrossbowItem)
                    || CrossbowItem.isCharged(using)
                    || !(player.level() instanceof ServerLevel level)
                    || EnchantmentUtil.level(level, using, Enchantments.QUICK_CHARGE) != 5) {
                quickChargeDelayed.remove(uuid);
                continue;
            }
            if (quickChargeDelayed.add(uuid)) {
                // 原版 V 级装填时间为 0；多保留一刻，合计 2 刻（0.10 秒）后才允许加载。
                player.useItemRemaining = 72000;
            }
        }
    }

    @EventHandler
    public void onTickEnd(ServerTickEndEvent event) {
        if (!expandedTargets.isEmpty()) {
            for (LivingEntity target : expandedTargets) {
                if (!target.isRemoved()) {
                    target.setBoundingBox(target.getDimensions(target.getPose()).makeBoundingBox(target.position()));
                }
            }
            expandedTargets.clear();
        }
        burn.tick();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onFireTickDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FIRE_TICK
                || !(event.getEntity() instanceof CraftLivingEntity craftTarget)
                || !(event.getDamageSource() instanceof CraftDamageSource craftSource)) {
            return;
        }
        DamageSource source = craftSource.getHandle();
        if (source.is(BURNING) || source.is(SEARING)) {
            return;
        }
        if (burn.isBurning(craftTarget.getHandle())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof CraftLivingEntity craftKilled)
                || !(event.getDamageSource() instanceof CraftDamageSource craftSource)) {
            return;
        }
        LivingEntity killed = craftKilled.getHandle();
        if (killed.level() instanceof ServerLevel level) {
            PaperAscensionLoot.adjustEquipment(event, killed, craftSource.getHandle(), level);
        }
    }

    @EventHandler
    public void onResourcesReloaded(ServerResourcesReloadedEvent event) {
        PaperAscensionLoot.reapply(((CraftServer) plugin.getServer()).getServer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        sweepAttacks.remove(uuid);
        quickChargeDelayed.remove(uuid);
    }

    private static double resistance(LivingEntity target) {
        return Math.max(0.0D, Math.min(1.0D, target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
    }

    private static double[] horizontalDirection(Vector vector, Vec3 arrowMotion) {
        double length = Math.hypot(vector.getX(), vector.getZ());
        if (length > 1.0E-6D) {
            return new double[]{vector.getX() / length, vector.getZ() / length};
        }
        double fallback = Math.hypot(arrowMotion.x, arrowMotion.z);
        if (fallback <= 1.0E-6D) {
            return new double[]{0.0D, 0.0D};
        }
        return new double[]{arrowMotion.x / fallback, arrowMotion.z / fallback};
    }

    private void setPierceLevel(AbstractArrow arrow, byte level) {
        if (SET_PIERCE_LEVEL == null) {
            return;
        }
        try {
            SET_PIERCE_LEVEL.invoke(arrow, level);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // 反射失败时保留原版穿透等级。
        }
    }

    private static Method findPierceLevelSetter() {
        try {
            Method method = AbstractArrow.class.getDeclaredMethod("setPierceLevel", byte.class);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ModInfo.LOGGER.warn("Unable to find AbstractArrow#setPierceLevel; piercing ascension disabled: {}",
                    e.toString());
            return null;
        }
    }

    private static ResourceKey<DamageType> damageType(String path) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ModInfo.id(path));
    }

    private static final class SweepContext {
        final boolean fullStrength;
        final int targetId;
        final int parentId;
        final int tick;
        boolean cooldownReset;
        boolean consumed;

        SweepContext(float strengthScale, int targetId, int parentId, int tick) {
            this.fullStrength = strengthScale > 0.9F;
            this.targetId = targetId;
            this.parentId = parentId;
            this.tick = tick;
        }
    }
}
