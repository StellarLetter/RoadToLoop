package me.stellarletter.enchants.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import me.stellarletter.enchants.paper.RoadToLoopPlugin;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Raw plugin-message helpers: Paper carries the same byte layout as the Fabric payload codecs. */
final class PaperPackets {
    private PaperPackets() {
    }

    static FriendlyByteBuf buffer() {
        return new FriendlyByteBuf(Unpooled.buffer());
    }

    static void send(ServerPlayer player, String channel, ByteBuf buf) {
        RoadToLoopPlugin plugin = RoadToLoopPlugin.get();
        if (plugin == null) {
            return;
        }
        byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        player.getBukkitEntity().sendPluginMessage(plugin, channel, bytes);
    }
}
