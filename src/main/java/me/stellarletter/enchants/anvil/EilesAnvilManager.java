package me.stellarletter.enchants.anvil;

import me.stellarletter.enchants.network.EilesDisplayPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 服务端的伊莱斯砧管理：
 * <ul>
 *   <li>验证/查询多方块结构（下层铁砧 + 上层由伊莱斯块物品放置的岩浆回退块）；</li>
 *   <li>把原版回退方块按玩家替换成模组的新方块状态（只发给装了新版本模组的客户端）；</li>
 *   <li>维护「哪些岩浆其实是伊莱斯块」的持久记录。</li>
 * </ul>
 */
public final class EilesAnvilManager {
    /** 假方块同步半径（格）。超出这个范围的模组客户端暂时看到回退方块。 */
    private static final int SYNC_RANGE = 128;
    private static final Map<UUID, SyncState> SYNC_STATES = new HashMap<>();
    private static boolean syncRequested;

    /** sent：最近一次同步给该玩家的显示位置 → 部件编号。 */
    private record SyncState(ResourceKey<Level> dimension, Map<BlockPos, Integer> sent) {
    }

    /** 该玩家此刻是否正把 pos 当成伊莱斯砧显示方块看待（此时不能再把真实方块状态发给他）。 */
    public static boolean isDisplayed(ServerPlayer player, BlockPos pos) {
        SyncState state = SYNC_STATES.get(player.getUUID());
        return state != null && state.dimension().equals(player.level().dimension()) && state.sent().containsKey(pos);
    }

    /**
     * 玩家与结构交互（放置/破坏/右键）或结构被命令改变后调用：请求在本刻末尾立即重发显示状态。
     * 该 payload 一定晚于同刻的方块更新与 ack，客户端渲染前拿到的最后状态就是显示方块。
     */
    public static void requestSync() {
        syncRequested = true;
    }

    public static boolean consumeSyncRequest() {
        boolean requested = syncRequested;
        syncRequested = false;
        return requested;
    }

    private EilesAnvilManager() {
    }

    public static boolean isActive(ServerLevel level, BlockPos anchor) {
        if (!EilesAnvilStructure.isStructure(level, anchor)) {
            return false;
        }
        EilesAnvilData data = EilesAnvilData.get(level);
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                if (!data.contains(anchor.offset(x, 1, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    public static Optional<BlockPos> findActive(ServerLevel level, BlockPos clicked) {
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 2; dy++) {
                for (int dz = 0; dz < 2; dz++) {
                    BlockPos anchor = clicked.offset(-dx, -dy, -dz);
                    if (isActive(level, anchor)) {
                        return Optional.of(anchor);
                    }
                }
            }
        }
        return Optional.empty();
    }

    public static void mark(ServerLevel level, BlockPos pos) {
        EilesAnvilData.get(level).add(pos);
    }

    public static boolean isMarked(ServerLevel level, BlockPos pos) {
        return EilesAnvilData.get(level).contains(pos);
    }

    public static void unmark(ServerLevel level, BlockPos pos) {
        EilesAnvilData.get(level).remove(pos);
    }

    /** 清理已经被破坏/替换的伊莱斯块记录。 */
    public static void validate(ServerLevel level) {
        EilesAnvilData data = EilesAnvilData.get(level);
        for (BlockPos pos : data.copySet()) {
            if (!EilesAnvilStructure.isTop(level.getBlockState(pos))) {
                data.remove(pos);
            }
        }
    }

    /** 每 20 刻调用：验证记录并向模组客户端同步新方块显示。 */
    public static void serverTick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            validate(level);
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(player, EilesDisplayPayload.TYPE)) {
                SYNC_STATES.remove(player.getUUID());
                continue;
            }
            syncPlayer(player);
        }
    }

    public static void onDisconnect(ServerPlayer player) {
        SYNC_STATES.remove(player.getUUID());
    }

    private static void syncPlayer(ServerPlayer player) {
        ServerLevel level = player.level();
        UUID uuid = player.getUUID();
        SyncState old = SYNC_STATES.get(uuid);
        if (old != null && !old.dimension().equals(level.dimension())) {
            old = null;
        }

        BlockPos origin = player.blockPosition();
        long rangeSq = (long) SYNC_RANGE * SYNC_RANGE;
        EilesAnvilData data = EilesAnvilData.get(level);

        Set<BlockPos> anchors = new HashSet<>();
        for (BlockPos top : data.copySet()) {
            if (top.distSqr(origin) > rangeSq) {
                continue;
            }
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    BlockPos anchor = new BlockPos(top.getX() - dx, top.getY() - 1, top.getZ() - dz);
                    if (isActive(level, anchor)) {
                        anchors.add(anchor);
                    }
                }
            }
        }

        Map<BlockPos, Integer> desired = new HashMap<>();
        Set<BlockPos> coveredTops = new HashSet<>();
        for (BlockPos anchor : anchors) {
            for (int x = 0; x < 2; x++) {
                for (int y = 0; y < 2; y++) {
                    for (int z = 0; z < 2; z++) {
                        BlockPos pos = anchor.offset(x, y, z);
                        int part = (x == 0 && y == 0 && z == 0)
                                ? EilesAnvilBlock.BIG_MODEL
                                : EilesAnvilBlock.INVISIBLE_PART;
                        desired.put(pos, part);
                        if (y == 1) {
                            coveredTops.add(pos);
                        }
                    }
                }
            }
        }
        for (BlockPos top : data.copySet()) {
            if (top.distSqr(origin) <= rangeSq && !coveredTops.contains(top)) {
                desired.put(top, EilesAnvilBlock.SINGLE);
            }
        }

        // 先记下新状态：撤销更新涉及的旧位置此时已不在显示集合里，会被正常发给客户端。
        SYNC_STATES.put(uuid, new SyncState(level.dimension(), Map.copyOf(desired)));
        // 撤销之前发过、现在不再需要的假方块：发回服务端世界里的真实（原版）方块状态。
        if (old != null) {
            for (BlockPos pos : old.sent().keySet()) {
                if (!desired.containsKey(pos)) {
                    player.connection.send(new ClientboundBlockUpdatePacket(pos, level.getBlockState(pos)));
                }
            }
        }
        // 每次都重发一遍显示状态，防止客户端区块重载后丢失假方块。
        if (!desired.isEmpty()) {
            List<EilesDisplayPayload.Entry> entries = new ArrayList<>(desired.size());
            for (Map.Entry<BlockPos, Integer> entry : desired.entrySet()) {
                entries.add(new EilesDisplayPayload.Entry(entry.getKey(), entry.getValue()));
            }
            ServerPlayNetworking.send(player, new EilesDisplayPayload(List.copyOf(entries)));
        }
    }
}
