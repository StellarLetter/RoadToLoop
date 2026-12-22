package me.stellarletter.enchants.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import me.stellarletter.enchants.paper.RoadToLoopPlugin;
import me.stellarletter.enchants.cost.CostKind;
import me.stellarletter.enchants.cost.CostStatusData;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/** Permanent cost status is only sent to clients that completed the roadtoloop handshake. */
public final class CostNetworking {
    public static final String CHANNEL_STATUS = "roadtoloop:cost_status";

    private CostNetworking() {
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
        FriendlyByteBuf buf = PaperPackets.buffer();
        buf.writeVarInt(entries.size());
        for (CostStatusPayload.Entry entry : entries) {
            buf.writeVarInt(entry.kind());
            buf.writeVarInt(entry.level());
        }
        PaperPackets.send(player, CHANNEL_STATUS, buf);
    }
}
