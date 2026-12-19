package me.stellarletter.enchants.network;

import me.stellarletter.enchants.cost.CostKind;
import me.stellarletter.enchants.cost.CostStatusData;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** 永久代价状态只发给装了模组的客户端；无 mod 客户端走原版回退逻辑。 */
public final class CostNetworking {
    private CostNetworking() {
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(CostStatusPayload.TYPE, CostStatusPayload.STREAM_CODEC);
    }

    public static boolean hasModClient(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, CostStatusPayload.TYPE);
    }

    public static void send(ServerPlayer player, CostStatusData data) {
        if (!hasModClient(player)) {
            return;
        }
        List<CostStatusPayload.Entry> entries = new ArrayList<>();
        for (CostKind kind : CostKind.values()) {
            int level = data.level(kind);
            if (level > 0) {
                entries.add(new CostStatusPayload.Entry(kind.ordinal(), level));
            }
        }
        ServerPlayNetworking.send(player, new CostStatusPayload(List.copyOf(entries)));
    }
}
