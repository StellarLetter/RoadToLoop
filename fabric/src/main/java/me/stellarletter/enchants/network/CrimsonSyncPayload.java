package me.stellarletter.enchants.network;

import me.stellarletter.enchants.ModInfo;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record CrimsonSyncPayload(int level, float progress, boolean absorbed) implements CustomPacketPayload {
    public static final Type<CrimsonSyncPayload> TYPE = new Type<>(ModInfo.id("crimson_sync"));

    public static final StreamCodec<ByteBuf, CrimsonSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CrimsonSyncPayload::level,
            ByteBufCodecs.FLOAT, CrimsonSyncPayload::progress,
            ByteBufCodecs.BOOL, CrimsonSyncPayload::absorbed,
            CrimsonSyncPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
