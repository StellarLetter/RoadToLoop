package com.cosmos.enchants.enchant;

import com.cosmos.enchants.ModInfo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Server-side steering for homing arrows. It deliberately performs no line-of-sight check and no
 * pathfinding: if the target is behind a wall, the arrow turns toward the wall and collides.
 */
public final class HomingHandler {
    private static final int[] RANGE = {24, 32, 40};
    private static final double[] HALF_ANGLE = {20.0D, 25.0D, 30.0D};
    private static final double[] MAX_TURN = {4.0D, 6.0D, 8.0D};
    private static final int SCAN_INTERVAL = 4;

    private static final Map<AbstractArrow, State> STATES = new WeakHashMap<>();

    private static final class State {
        Entity target;
        int nextScanTick;
    }

    private HomingHandler() {
    }

    public static void onArrowTick(AbstractArrow arrow) {
        if (arrow.level().isClientSide()) {
            return;
        }
        if (!(arrow.level() instanceof ServerLevel level)) {
            return;
        }
        int enchantLevel = EnchantmentUtil.level(level, arrow.getWeaponItem(), ModInfo.enchantment("homing"));
        if (enchantLevel <= 0) {
            STATES.remove(arrow);
            return;
        }
        int index = Math.max(0, Math.min(enchantLevel, 3) - 1);
        double range = RANGE[index];
        State state = STATES.computeIfAbsent(arrow, ignored -> new State());
        if (state.target != null && !isStillValid(level, arrow, state.target, range)) {
            state.target = null;
        }
        if (state.target == null && arrow.tickCount >= state.nextScanTick) {
            state.target = acquire(level, arrow, range, HALF_ANGLE[index]);
            state.nextScanTick = arrow.tickCount + SCAN_INTERVAL;
        }
        if (state.target == null) {
            return;
        }
        steer(arrow, state.target, MAX_TURN[index]);
    }

    private static boolean isStillValid(ServerLevel level, AbstractArrow arrow, Entity target, double range) {
        if (!(target instanceof LivingEntity living) || !living.isAlive() || living.isRemoved() || living.isSpectator()) {
            return false;
        }
        if (target instanceof Player player && !level.getGameRules().get(GameRules.PVP)) {
            return false;
        }
        return arrow.distanceToSqr(target) <= range * range * 2.25D;
    }

    private static Entity acquire(ServerLevel level, AbstractArrow arrow, double range, double halfAngleDegrees) {
        Vec3 velocity = arrow.getDeltaMovement();
        if (velocity.lengthSqr() < 1.0E-5D) {
            return null;
        }
        Vec3 direction = velocity.normalize();
        AABB box = arrow.getBoundingBox().inflate(range);
        double cosLimit = Math.cos(Math.toRadians(halfAngleDegrees));
        Entity owner = arrow.getOwner();
        Entity best = null;
        double bestDistance = Double.MAX_VALUE;

        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, box, entity -> {
            if (!entity.isAlive() || entity.isSpectator() || entity.isRemoved()) {
                return false;
            }
            if (owner != null && (entity == owner || owner.isAlliedTo(entity))) {
                return false;
            }
            if (entity instanceof Player && !level.getGameRules().get(GameRules.PVP)) {
                return false;
            }
            if (owner != null && entity instanceof TamableAnimal tame && tame.getOwner() == owner) {
                return false;
            }
            return true;
        })) {
            Vec3 toTarget = candidate.position().add(0.0D, candidate.getBbHeight() * 0.5D, 0.0D)
                    .subtract(arrow.position());
            double distance = toTarget.length();
            if (distance < 0.001D || distance > range) {
                continue;
            }
            if (toTarget.normalize().dot(direction) < cosLimit) {
                continue;
            }
            if (distance < bestDistance) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static void steer(AbstractArrow arrow, Entity target, double maxTurnDegrees) {
        Vec3 velocity = arrow.getDeltaMovement();
        double speed = velocity.length();
        if (speed < 1.0E-4D) {
            return;
        }
        Vec3 current = velocity.scale(1.0D / speed);
        Vec3 targetPoint = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        double distance = arrow.position().distanceTo(targetPoint);
        Vec3 desired = targetPoint.subtract(arrow.position());
        // A small lead helps against moving targets without adding obstacle avoidance.
        if (speed > 0.0D) {
            desired = desired.add(target.getDeltaMovement().scale(Math.min(distance / speed, 10.0D) * 0.35D));
        }
        if (desired.lengthSqr() < 1.0E-8D) {
            return;
        }
        desired = desired.normalize();
        double dot = Math.max(-1.0D, Math.min(1.0D, current.dot(desired)));
        double angle = Math.acos(dot);
        double maxTurn = Math.toRadians(maxTurnDegrees);
        Vec3 newDirection;
        if (angle <= maxTurn || angle < 1.0E-6D) {
            newDirection = desired;
        } else {
            double sin = Math.sin(angle);
            double t = maxTurn / angle;
            double a = Math.sin((1.0D - t) * angle) / sin;
            double b = Math.sin(t * angle) / sin;
            newDirection = current.scale(a).add(desired.scale(b)).normalize();
        }
        arrow.setDeltaMovement(newDirection.scale(speed));
        arrow.syncVelocity = true;
    }
}
