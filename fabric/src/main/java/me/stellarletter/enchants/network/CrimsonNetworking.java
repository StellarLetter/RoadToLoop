package me.stellarletter.enchants.network;

import me.stellarletter.enchants.xp.CrimsonXpData;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class CrimsonNetworking {
    private CrimsonNetworking() {
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(CrimsonSyncPayload.TYPE, CrimsonSyncPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SpecialShelvesPayload.TYPE, SpecialShelvesPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ShelfUiPayload.TYPE, ShelfUiPayload.STREAM_CODEC);
    }

    public static boolean hasModClient(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, CrimsonSyncPayload.TYPE);
    }

    public static boolean canSendSpecialShelves(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, SpecialShelvesPayload.TYPE);
    }

    public static void send(ServerPlayer player, CrimsonXpData data) {
        if (hasModClient(player)) {
            ServerPlayNetworking.send(player, new CrimsonSyncPayload(data.level(), data.progress(), data.absorbed()));
        }
    }

    public static void sendSpecialShelves(ServerPlayer player, List<BlockPos> shelves) {
        if (ServerPlayNetworking.canSend(player, SpecialShelvesPayload.TYPE)) {
            ServerPlayNetworking.send(player, new SpecialShelvesPayload(List.copyOf(shelves)));
        }
    }

    public static void sendShelfUi(ServerPlayer player, int containerId) {
        if (hasModClient(player)) {
            ServerPlayNetworking.send(player, new ShelfUiPayload(containerId));
        }
    }
}
