package me.stellarletter.enchants.potion;

import me.stellarletter.enchants.ModInfo;
import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.network.PotionNetworking;
import me.stellarletter.enchants.network.PotionStatusPayload;
import me.stellarletter.enchants.paper.PaperPlayerData;
import net.minecraft.core.BlockPos;
import org.bukkit.NamespacedKey;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * 自定义药水状态的服务端管理：持续时间、触及距离属性、发光药水的光源方块、伪翼的滑翔判定、
 * 危险 / 和平对刷怪的半径判定，以及向装了模组的客户端同步。
 */
public final class PotionStatusManager {
    private static final Identifier REACH_BLOCK_MODIFIER = ModInfo.id("potion_reach_block");
    private static final Identifier REACH_ENTITY_MODIFIER = ModInfo.id("potion_reach_entity");
    /** 会显示在 HUD / 计分板上的自定义状态（发光由原版发光效果自带显示）。 */
    private static final List<PotionKind> DISPLAY_KINDS = List.of(
            PotionKind.REACH, PotionKind.FAKE_WINGS, PotionKind.DANGER, PotionKind.PEACE, PotionKind.MARK);
    /** 客户端（LocalPlayer）是否有伪翼状态；由客户端初始化时注入。 */
    private static BooleanSupplier clientFakeWings = () -> false;

    private PotionStatusManager() {
    }

    public static void setClientFakeWingsCheck(BooleanSupplier check) {
        clientFakeWings = check;
    }

    private static final NamespacedKey KEY = PaperPlayerData.key("potion_status");

    public static PotionStatusData get(ServerPlayer player) {
        return PaperPlayerData.get(player, KEY, PotionStatusData.CODEC, PotionStatusData.EMPTY);
    }

    private static void store(ServerPlayer player, PotionStatusData data) {
        PaperPlayerData.set(player, KEY, PotionStatusData.CODEC, data);
    }

    public static boolean has(ServerPlayer player, PotionKind kind) {
        return kind.hasMarker() && get(player).has(kind);
    }

    public static int remaining(ServerPlayer player, PotionKind kind) {
        return get(player).remaining(kind);
    }

    /**
     * 由 {@code LivingEntity#addEffect} 的 mixin 调用：把隐形幸运标记转成自定义状态。
     */
    public static void applyMarker(LivingEntity entity, PotionKind kind, int ticks) {
        if (!(entity instanceof ServerPlayer player) || !kind.hasMarker()) {
            return;
        }
        PotionStatusData data = get(player);
        int current = data.remaining(kind);
        int updated = Math.max(current, ticks);
        if (updated != current) {
            data = data.withRemaining(kind, updated);
            store(player, data);
        }
        if (kind == PotionKind.REACH) {
            ensureReach(player, true);
        }
        if (updated != current) {
            sync(player, data);
        }
    }

    /** 每个服务端刻调用。 */
    public static void serverTick(ServerPlayer player) {
        PotionStatusData data = get(player);
        Map<String, Integer> remaining = data.mutableRemaining();
        boolean expiredAny = false;
        for (PotionKind kind : PotionKind.values()) {
            if (!kind.hasMarker()) {
                continue;
            }
            Integer current = remaining.get(kind.id());
            if (current == null) {
                continue;
            }
            if (current <= 1) {
                remaining.remove(kind.id());
                expiredAny = true;
                onExpired(player, kind);
            } else {
                remaining.put(kind.id(), current - 1);
            }
        }

        List<PotionStatusData.LightPos> lights = data.lights();
        if (remaining.containsKey(PotionKind.GLOW.id())) {
            if (player.tickCount % 10 == 0) {
                lights = maintainGlowLight(player, lights);
            }
        } else if (!lights.isEmpty()) {
            removeLights(player, lights, null);
            lights = List.of();
        }

        PotionStatusData updated = new PotionStatusData(Map.copyOf(remaining), List.copyOf(lights));
        if (!updated.equals(data)) {
            store(player, updated);
        }
        ensureReach(player, remaining.containsKey(PotionKind.REACH.id()));
        if (expiredAny || (player.tickCount % 10 == 0 && !updated.equals(data))) {
            sync(player, updated);
        }
    }

    /** 玩家加入时：恢复触及距离属性并同步客户端、清理上次残留的光源。 */
    public static void onJoin(ServerPlayer player) {
        PotionStatusData data = get(player);
        ensureReach(player, data.has(PotionKind.REACH));
        sync(player, data);
    }

    /** 玩家下线时：回收该玩家的光源方块（状态数据保留）。 */
    public static void onDisconnect(ServerPlayer player) {
        PotionStatusData data = get(player);
        if (!data.lights().isEmpty()) {
            removeLights(player, data.lights(), null);
            store(player, data.withLights(List.of()));
        }
    }

    /** 清空玩家的全部自定义状态（死亡、喝牛奶、被 /effect clear 时）。 */
    public static void clearAll(ServerPlayer player) {
        PotionStatusData data = get(player);
        if (!data.lights().isEmpty()) {
            removeLights(player, data.lights(), null);
        }
        ensureReach(player, false);
        if (!data.equals(PotionStatusData.EMPTY)) {
            store(player, PotionStatusData.EMPTY);
        }
        sync(player, PotionStatusData.EMPTY);
    }

    private static void onExpired(ServerPlayer player, PotionKind kind) {
        if (kind == PotionKind.REACH) {
            ensureReach(player, false);
        } else if (kind == PotionKind.FAKE_WINGS) {
            if (player.isFallFlying() && !wearsGlider(player)) {
                player.stopFallFlying();
            }
        }
    }

    private static void sync(ServerPlayer player, PotionStatusData data) {
        List<PotionStatusPayload.Entry> entries = new ArrayList<>();
        for (PotionKind kind : DISPLAY_KINDS) {
            int ticks = data.remaining(kind);
            if (ticks > 0) {
                entries.add(new PotionStatusPayload.Entry(kind.ordinal(), ticks));
            }
        }
        PotionNetworking.send(player, entries);
    }

    private static void ensureReach(ServerPlayer player, boolean active) {
        applyReachModifier(player, Attributes.BLOCK_INTERACTION_RANGE, REACH_BLOCK_MODIFIER,
                ModConfig.reachBonusBlock, active);
        applyReachModifier(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_ENTITY_MODIFIER,
                ModConfig.reachBonusEntity, active);
    }

    private static void applyReachModifier(
            ServerPlayer player, Holder<Attribute> attribute, Identifier id, double amount, boolean active) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (active && amount > 0.0D) {
            AttributeModifier existing = instance.getModifier(id);
            if (existing == null || existing.amount() != amount) {
                instance.addOrUpdateTransientModifier(
                        new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
            }
        } else if (instance.hasModifier(id)) {
            instance.removeModifier(id);
        }
    }

    // ---- 发光药水：在玩家脚下放一个 15 级光源方块（原版 light 方块，无碰撞、不可见） ----

    private static List<PotionStatusData.LightPos> maintainGlowLight(
            ServerPlayer player, List<PotionStatusData.LightPos> lights) {
        ServerLevel level = player.level();
        BlockPos target = player.blockPosition();
        String dimension = level.dimension().identifier().toString();
        PotionStatusData.LightPos targetRecord = new PotionStatusData.LightPos(
                dimension, target.getX(), target.getY(), target.getZ());
        if (lights.size() == 1 && lights.getFirst().equals(targetRecord)) {
            return lights;
        }
        List<PotionStatusData.LightPos> result = new ArrayList<>();
        for (PotionStatusData.LightPos pos : lights) {
            if (pos.equals(targetRecord)) {
                result.add(pos);
            } else {
                removeLight(player, pos);
            }
        }
        if (!result.contains(targetRecord)) {
            BlockState state = level.getBlockState(target);
            if (state.isAir()) {
                level.setBlock(target, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
                result.add(targetRecord);
            }
        }
        return result;
    }

    private static void removeLights(
            ServerPlayer player, List<PotionStatusData.LightPos> lights, PotionStatusData.LightPos keep) {
        for (PotionStatusData.LightPos pos : lights) {
            if (!pos.equals(keep)) {
                removeLight(player, pos);
            }
        }
    }

    private static void removeLight(ServerPlayer player, PotionStatusData.LightPos pos) {
        ServerLevel level = resolveLevel(player, pos.dimension());
        if (level == null) {
            return;
        }
        BlockPos blockPos = new BlockPos(pos.x(), pos.y(), pos.z());
        if (!level.isLoaded(blockPos)) {
            return;
        }
        if (level.getBlockState(blockPos).is(Blocks.LIGHT)) {
            level.setBlock(blockPos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private static ServerLevel resolveLevel(ServerPlayer player, String dimensionId) {
        ServerLevel current = player.level();
        if (current.dimension().identifier().toString().equals(dimensionId)) {
            return current;
        }
        var server = current.getServer();
        Identifier id = Identifier.tryParse(dimensionId);
        if (server == null || id == null) {
            return null;
        }
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    // ---- 伪翼 ----

    /** 是否穿着真正的滑翔装备（鞘翅 / 其他模组滑翔件）。 */
    public static boolean wearsGlider(Player player) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (LivingEntity.canGlideUsing(player.getItemBySlot(slot), slot)) {
                return true;
            }
        }
        return false;
    }

    /** 玩家当前是否有伪翼状态（客户端读同步下来的状态）。 */
    public static boolean fakeWingsActive(Player player) {
        if (player.level().isClientSide()) {
            return clientFakeWings.getAsBoolean();
        }
        return player instanceof ServerPlayer serverPlayer && has(serverPlayer, PotionKind.FAKE_WINGS);
    }

    // ---- 危险 / 和平：刷怪半径影响 ----

    /**
     * 该区块是否有处于危险 / 和平状态的玩家（在自然刷怪的 8 区块半径内）；有多个时取离区块最近的玩家。
     * 没有则返回 null。
     */
    public static PotionKind spawnInfluence(ServerLevel level, ChunkPos chunkPos) {
        ServerPlayer nearest = null;
        PotionKind nearestKind = null;
        double bestDistance = Double.MAX_VALUE;
        double centerX = chunkPos.getMinBlockX() + 8.0D;
        double centerZ = chunkPos.getMinBlockZ() + 8.0D;
        for (ServerPlayer player : level.players()) {
            boolean danger = has(player, PotionKind.DANGER);
            boolean peace = has(player, PotionKind.PEACE);
            if (!danger && !peace) {
                continue;
            }
            int chunkX = player.blockPosition().getX() >> 4;
            int chunkZ = player.blockPosition().getZ() >> 4;
            if (Math.abs(chunkX - chunkPos.x()) > 8 || Math.abs(chunkZ - chunkPos.z()) > 8) {
                continue;
            }
            double dx = player.getX() - centerX;
            double dz = player.getZ() - centerZ;
            double distance = dx * dx + dz * dz;
            if (distance < bestDistance) {
                bestDistance = distance;
                nearest = player;
                nearestKind = danger ? PotionKind.DANGER : PotionKind.PEACE;
            }
        }
        return nearest == null ? null : nearestKind;
    }

    // ---- 标记药水：攻击命中时给目标 25 秒发光 ----

    public static void onEntityDamagedByPlayer(ServerPlayer attacker, LivingEntity target, boolean blocked, float damageTaken) {
        if (blocked || damageTaken <= 0.0F || target == attacker) {
            return;
        }
        if (!has(attacker, PotionKind.MARK)) {
            return;
        }
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, MARK_GLOW_TICKS, 0), attacker);
    }

    public static final int MARK_GLOW_TICKS = 25 * 20;
}
