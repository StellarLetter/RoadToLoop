package me.stellarletter.enchants.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import me.stellarletter.enchants.paper.RoadToLoopPlugin;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Client-only fake block display state for roadtoloop:eiles_anvil. */
public record EilesDisplayPayload(List<Entry> entries) {
    public static final String CHANNEL = "roadtoloop:eiles_display";

    public record Entry(BlockPos pos, int part) {
    }

    public static void init() {
        RoadToLoopPlugin plugin = RoadToLoopPlugin.get();
        if (plugin != null) {
            plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
        }
    }

    public static boolean canSend(ServerPlayer player) {
        RoadToLoopPlugin plugin = RoadToLoopPlugin.get();
        return plugin != null && plugin.isModClient(player.getUUID());
    }

    public static void send(ServerPlayer player, List<Entry> entries) {
        RoadToLoopPlugin plugin = RoadToLoopPlugin.get();
        if (plugin == null || !plugin.isModClient(player.getUUID())) {
            return;
        }
        FriendlyByteBuf buf = PaperPackets.buffer();
        buf.writeVarInt(entries.size());
        for (Entry entry : entries) {
            buf.writeLong(entry.pos().asLong());
            buf.writeVarInt(entry.part());
        }
        PaperPackets.send(player, CHANNEL, buf);
    }
}
