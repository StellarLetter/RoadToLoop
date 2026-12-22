package me.stellarletter.enchants.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import me.stellarletter.enchants.paper.RoadToLoopPlugin;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class PotionNetworking {
    public static final String CHANNEL_STATUS = "roadtoloop:potion_status";

    private PotionNetworking() {
    }

    public static void init() {
        RoadToLoopPlugin plugin = RoadToLoopPlugin.get();
        if (plugin != null) {
            plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL_STATUS);
        }
    }

    public static boolean hasModClient(ServerPlayer player) {
        RoadToLoopPlugin plugin = RoadToLoopPlugin.get();
        return plugin != null && plugin.isModClient(player.getUUID());
    }

    public static void send(ServerPlayer player, List<PotionStatusPayload.Entry> entries) {
        if (!hasModClient(player)) {
            return;
        }
        FriendlyByteBuf buf = PaperPackets.buffer();
        buf.writeVarInt(entries.size());
        for (PotionStatusPayload.Entry entry : entries) {
            buf.writeVarInt(entry.kind());
            buf.writeVarInt(entry.ticks());
        }
        PaperPackets.send(player, CHANNEL_STATUS, buf);
    }
}
