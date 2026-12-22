package me.stellarletter.enchants.network;

import io.netty.buffer.ByteBuf;
import me.stellarletter.enchants.ModInfo;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent by the client mod right after joining. Paper plugin servers use it to decide whether the
 * player gets the full (modded-client) experience; Fabric servers register the type but ignore it.
 * Full wire layout: VarInt protocolVersion.
 */
public record HandshakePayload(int protocolVersion) implements CustomPacketPayload {
    public static final int PROTOCOL_VERSION = 1;
    public static final Type<HandshakePayload> TYPE = new Type<>(ModInfo.id("handshake"));

    public static final StreamCodec<ByteBuf, HandshakePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HandshakePayload::protocolVersion,
            HandshakePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
