package me.stellarletter.enchants.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class PotionNetworking {
    private PotionNetworking() {
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(PotionStatusPayload.TYPE, PotionStatusPayload.STREAM_CODEC);
    }

    public static boolean hasModClient(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, PotionStatusPayload.TYPE);
    }

    public static void send(ServerPlayer player, List<PotionStatusPayload.Entry> entries) {
        if (hasModClient(player)) {
            ServerPlayNetworking.send(player, new PotionStatusPayload(List.copyOf(entries)));
        }
    }
}
