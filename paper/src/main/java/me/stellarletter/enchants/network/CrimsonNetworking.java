package me.stellarletter.enchants.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import me.stellarletter.enchants.paper.RoadToLoopPlugin;
import me.stellarletter.enchants.xp.CrimsonXpData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class CrimsonNetworking {
    public static final String CHANNEL_SYNC = "roadtoloop:crimson_sync";
    public static final String CHANNEL_SHELVES = "roadtoloop:special_shelves";
    public static final String CHANNEL_SHELF_UI = "roadtoloop:shelf_ui";

    private CrimsonNetworking() {
    }

    public static void init() {
        RoadToLoopPlugin plugin = RoadToLoopPlugin.get();
        if (plugin != null) {
            plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL_SYNC);
            plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL_SHELVES);
            plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL_SHELF_UI);
        }
    }

    public static boolean hasModClient(ServerPlayer player) {
        RoadToLoopPlugin plugin = RoadToLoopPlugin.get();
        return plugin != null && plugin.isModClient(player.getUUID());
    }

    public static boolean canSendSpecialShelves(ServerPlayer player) {
        return hasModClient(player);
    }

    public static void send(ServerPlayer player, CrimsonXpData data) {
        if (!hasModClient(player)) {
            return;
        }
        FriendlyByteBuf buf = PaperPackets.buffer();
        buf.writeVarInt(data.level());
        buf.writeFloat(data.progress());
        buf.writeBoolean(data.absorbed());
        PaperPackets.send(player, CHANNEL_SYNC, buf);
    }

    public static void sendSpecialShelves(ServerPlayer player, List<BlockPos> shelves) {
        if (!canSendSpecialShelves(player)) {
            return;
        }
        FriendlyByteBuf buf = PaperPackets.buffer();
        buf.writeVarInt(shelves.size());
        for (BlockPos pos : shelves) {
            buf.writeInt(pos.getX());
            buf.writeInt(pos.getY());
            buf.writeInt(pos.getZ());
        }
        PaperPackets.send(player, CHANNEL_SHELVES, buf);
    }

    public static void sendShelfUi(ServerPlayer player, int containerId) {
        if (!hasModClient(player)) {
            return;
        }
        FriendlyByteBuf buf = PaperPackets.buffer();
        buf.writeVarInt(containerId);
        PaperPackets.send(player, CHANNEL_SHELF_UI, buf);
    }
}
