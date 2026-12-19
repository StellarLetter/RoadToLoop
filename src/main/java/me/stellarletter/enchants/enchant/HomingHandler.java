package me.stellarletter.enchants.enchant;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.config.ModConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Server-side steering for homing arrows. The target is chosen once when the bow/crossbow starts
 * being drawn, using the smallest angle from the player's crosshair. It is kept during the draw
 * and inherited by arrows fired from that draw. There is no in-flight re-acquisition and no
 * line-of-sight/pathfinding: a target behind a wall will make the arrow turn into the wall.
 */
public final class HomingHandler {
    private static final int[] RANGE = {24, 32, 40};
    /** Maximum angle from the crosshair when the target is first selected. */
    private static final double[] HALF_ANGLE_DEGREES = {20.0D, 25.0D, 30.0D};
    private static final double MAX_TURN_DEGREES_PER_SECOND = 60.0D;
    private static final double TICK_SECONDS = 0.05D;
    private static final double PID_KP = 6.0D;
    private static final double PID_KI = 0.05D;
    private static final double PID_KD = 0.15D;
    private static final double PID_INTEGRAL_LIMIT = 50.0D;
    private static final int DRAW_LOCK_GRACE_TICKS = 40;

    private static final Map<AbstractArrow, State> STATES = new WeakHashMap<>();
    private static final Map<Player, DrawLock> DRAWS = new WeakHashMap<>();

    private static final class State {
        Entity target;
        boolean initialized;
        boolean loggedFirstTick;
        int debugSteerTicks;
        double integral;
        double lastErrorDegrees;
        boolean hasLastError;

        void resetPid() {
            this.integral = 0.0D;
            this.lastErrorDegrees = 0.0D;
            this.hasLastError = false;
        }
    }

    private static final class DrawLock {
        boolean using;
        Entity target;
        int graceTicks;
    }

    private HomingHandler() {
    }

    /**
     * Called every server tick to maintain the target selected when a player starts drawing a
     * homing bow/crossbow, including the short hand-off window after the shot is released.
     */
    public static void onServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            updateDrawLock(player);
        }
    }

    public static void onArrowTick(AbstractArrow arrow) {
        if (arrow.level().isClientSide()) {
            return;
        }
        if (!(arrow.level() instanceof ServerLevel level)) {
            return;
        }
        // 原版 firedFromWeapon 对非玩家武器射出的箭（骷髅、发射器、旧存档等）是 null，
        // getWeaponItem() 不再像旧版本那样回退成 EMPTY，必须先判空。
        ItemStack weapon = arrow.getWeaponItem();
        if (weapon == null || weapon.isEmpty()) {
            STATES.remove(arrow);
            return;
        }
        int enchantLevel = EnchantmentUtil.level(level, weapon, ModInfo.enchantment("homing"));
        if (enchantLevel <= 0) {
            STATES.remove(arrow);
            return;
        }

        int index = Math.max(0, Math.min(enchantLevel, 3) - 1);
        double range = RANGE[index];
        double halfAngle = HALF_ANGLE_DEGREES[index];
        State state = STATES.computeIfAbsent(arrow, ignored -> new State());
        Entity previousTarget = state.target;

        if (!state.initialized) {
            state.initialized = true;
            if (arrow.getOwner() instanceof Player player) {
                DrawLock draw = DRAWS.get(player);
                if (draw != null) {
                    state.target = draw.target;
                }
            }
        }

        Vec3 velocity = arrow.getDeltaMovement();
        Vec3 direction = velocity.lengthSqr() >= 1.0E-6D ? velocity.normalize() : null;
        if (ModConfig.debug && !state.loggedFirstTick) {
            state.loggedFirstTick = true;
            ModInfo.LOGGER.info(
                    "[homing] arrow {} first tick: level={} claimed={} speed={} targetAngle={}",
                    arrow.getId(),
                    enchantLevel,
                    state.target == null ? "none" : state.target.getType().toShortString(),
                    velocity.length(),
                    angleDegrees(arrow.position(), direction, state.target)
            );
        }
        if (state.target != null && !lockStillValid(
                level,
                arrow.getOwner(),
                state.target,
                arrow.position(),
                direction,
                range,
                halfAngle
        )) {
            if (ModConfig.debug) {
                ModInfo.LOGGER.info(
                        "[homing] arrow {} lost target {}: angle={} degrees, distance={}",
                        arrow.getId(),
                        state.target.getType().toShortString(),
                        angleDegrees(arrow.position(), direction, state.target),
                        arrow.position().distanceTo(targetCenter(state.target))
                );
            }
            state.target = null;
        }

        if (state.target != previousTarget) {
            state.resetPid();
        }
        if (state.target == null) {
            return;
        }

        steer(arrow, state, state.target);
    }

    private static void updateDrawLock(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        ItemStack useItem = player.isUsingItem() ? player.getUseItem() : ItemStack.EMPTY;
        int enchantLevel = EnchantmentUtil.level(level, useItem, ModInfo.enchantment("homing"));
        DrawLock lock = DRAWS.get(player);

        if (enchantLevel > 0) {
            int index = Math.max(0, Math.min(enchantLevel, 3) - 1);
            double range = RANGE[index];
            double halfAngle = HALF_ANGLE_DEGREES[index];

            if (lock == null || !lock.using) {
                // Start of a new draw: pick the legal target with the smallest crosshair offset.
                lock = new DrawLock();
                lock.using = true;
                DRAWS.put(player, lock);
                Vec3 view = player.getViewVector(1.0F).normalize();
                lock.target = selectInitialTarget(
                        level,
                        player,
                        player.getEyePosition(),
                        view,
                        range,
                        halfAngle
                );
                if (ModConfig.debug) {
                    ModInfo.LOGGER.info(
                            "[homing] draw start: player={} level={} target={} angle={}",
                            player.getScoreboardName(),
                            enchantLevel,
                            lock.target == null ? "none" : lock.target.getType().toShortString(),
                            angleDegrees(player.getEyePosition(), view, lock.target)
                    );
                }
            } else if (lock.target != null && !lockStillValid(
                    level,
                    player,
                    lock.target,
                    player.getEyePosition(),
                    player.getViewVector(1.0F),
                    range,
                    halfAngle
            )) {
                if (ModConfig.debug) {
                    ModInfo.LOGGER.info(
                            "[homing] draw lock lost: player={} target={} angle={} degrees, distance={}",
                            player.getScoreboardName(),
                            lock.target.getType().toShortString(),
                            angleDegrees(player.getEyePosition(), player.getViewVector(1.0F), lock.target),
                            player.getEyePosition().distanceTo(targetCenter(lock.target))
                    );
                }
                lock.target = null;
            }
        } else if (lock != null) {
            if (lock.using) {
                lock.using = false;
                lock.graceTicks = DRAW_LOCK_GRACE_TICKS;
                if (ModConfig.debug) {
                    ModInfo.LOGGER.info(
                            "[homing] draw ended: player={} target={} angle={}",
                            player.getScoreboardName(),
                            lock.target == null ? "none" : lock.target.getType().toShortString(),
                            angleDegrees(player.getEyePosition(), player.getViewVector(1.0F), lock.target)
                    );
                }
            } else if (--lock.graceTicks <= 0) {
                DRAWS.remove(player);
            }
        }
    }

    private static Entity selectInitialTarget(
            ServerLevel level,
            LivingEntity owner,
            Vec3 origin,
            Vec3 viewDirection,
            double range,
            double halfAngleDegrees
    ) {
        if (viewDirection.lengthSqr() < 1.0E-8D) {
            return null;
        }
        Vec3 direction = viewDirection.normalize();
        double cosLimit = Math.cos(Math.toRadians(halfAngleDegrees));
        AABB box = owner.getBoundingBox().inflate(range);
        Entity best = null;
        double bestDot = -Double.MAX_VALUE;

        for (LivingEntity candidate : level.getEntitiesOfClass(
                LivingEntity.class,
                box,
                entity -> isValidCandidate(level, owner, entity)
        )) {
            Vec3 toTarget = targetCenter(candidate).subtract(origin);
            double distance = toTarget.length();
            if (distance < 0.001D || distance > range) {
                continue;
            }
            double dot = toTarget.scale(1.0D / distance).dot(direction);
            if (dot < cosLimit) {
                continue;
            }
            if (best == null || dot > bestDot) {
                best = candidate;
                bestDot = dot;
            }
        }
        return best;
    }

    private static boolean lockStillValid(
            ServerLevel level,
            Entity owner,
            Entity target,
            Vec3 origin,
            Vec3 direction,
            double range,
            double halfAngleDegrees
    ) {
        if (!isValidCandidate(level, owner, target)) {
            return false;
        }
        Vec3 toTarget = targetCenter(target).subtract(origin);
        double distanceSqr = toTarget.lengthSqr();
        if (distanceSqr > range * range * 2.25D) {
            return false;
        }
        if (distanceSqr < 1.0E-6D || direction == null) {
            return true;
        }
        double dot = toTarget.scale(1.0D / Math.sqrt(distanceSqr)).dot(direction.normalize());
        return dot >= Math.cos(Math.toRadians(halfAngleDegrees));
    }

    private static boolean isValidCandidate(ServerLevel level, Entity owner, Entity candidate) {
        if (!(candidate instanceof LivingEntity living)
                || !living.isAlive()
                || living.isRemoved()
                || living.isSpectator()
                || living.level() != level) {
            return false;
        }
        if (owner != null && (candidate == owner || owner.isAlliedTo(candidate))) {
            return false;
        }
        if (candidate instanceof Player && !level.getGameRules().get(GameRules.PVP)) {
            return false;
        }
        if (owner != null && candidate instanceof TamableAnimal tame && tame.getOwner() == owner) {
            return false;
        }
        return true;
    }

    private static Vec3 targetCenter(Entity target) {
        return target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
    }

    private static double angleDegrees(Vec3 origin, Vec3 direction, Entity target) {
        if (target == null || direction == null) {
            return Double.NaN;
        }
        Vec3 toTarget = targetCenter(target).subtract(origin);
        if (toTarget.lengthSqr() < 1.0E-8D) {
            return 0.0D;
        }
        double dot = Math.max(-1.0D, Math.min(1.0D, toTarget.normalize().dot(direction.normalize())));
        return Math.toDegrees(Math.acos(dot));
    }

    private static void steer(AbstractArrow arrow, State state, Entity target) {
        Vec3 velocity = arrow.getDeltaMovement();
        double speed = velocity.length();
        if (speed < 1.0E-4D) {
            return;
        }
        Vec3 current = velocity.scale(1.0D / speed);
        Vec3 targetPoint = targetCenter(target);
        double distance = arrow.position().distanceTo(targetPoint);
        Vec3 desired = targetPoint.subtract(arrow.position());

        // Keep the original light lead so PID still works against moving targets.
        desired = desired.add(target.getDeltaMovement().scale(Math.min(distance / speed, 10.0D) * 0.35D));
        if (desired.lengthSqr() < 1.0E-8D) {
            return;
        }
        desired = desired.normalize();

        double dot = Math.max(-1.0D, Math.min(1.0D, current.dot(desired)));
        double angle = Math.acos(dot);
        if (angle < 1.0E-6D) {
            state.lastErrorDegrees = 0.0D;
            state.hasLastError = true;
            return;
        }

        double errorDegrees = Math.toDegrees(angle);
        double maxTurn = Math.toRadians(pidTurnDegrees(state, errorDegrees));
        if (ModConfig.debug && state.debugSteerTicks < 20) {
            state.debugSteerTicks++;
            ModInfo.LOGGER.info(
                    "[homing] arrow {} steer tick {}: speed={} leadError={} targetAngle={} stepDeg={} distance={}",
                    arrow.getId(),
                    arrow.tickCount,
                    speed,
                    errorDegrees,
                    angleDegrees(arrow.position(), current, target),
                    Math.toDegrees(maxTurn),
                    distance
            );
        }
        Vec3 newDirection;
        if (angle <= maxTurn) {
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

    /**
     * PID on the angle error. The output is an angular speed in degrees/second, clamped to
     * +/-60 and converted to degrees/tick with the fixed 20 TPS server step.
     */
    private static double pidTurnDegrees(State state, double errorDegrees) {
        double derivative = state.hasLastError
                ? (errorDegrees - state.lastErrorDegrees) / TICK_SECONDS
                : 0.0D;
        double integralCandidate = state.integral + errorDegrees * TICK_SECONDS;
        double rawOutput = PID_KP * errorDegrees
                + PID_KI * integralCandidate
                + PID_KD * derivative;
        double limitedOutput = Math.max(0.0D, Math.min(MAX_TURN_DEGREES_PER_SECOND, rawOutput));

        // Conditional integration prevents wind-up while the turn-rate limit is saturated.
        if (Math.abs(rawOutput) <= MAX_TURN_DEGREES_PER_SECOND) {
            state.integral = Math.max(0.0D, Math.min(PID_INTEGRAL_LIMIT, integralCandidate));
        }
        state.lastErrorDegrees = errorDegrees;
        state.hasLastError = true;
        return limitedOutput * TICK_SECONDS;
    }
}
