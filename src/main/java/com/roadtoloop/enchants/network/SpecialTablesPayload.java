package com.roadtoloop.enchants.network;

import com.roadtoloop.enchants.ModInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

public record SpecialTablesPayload(List<BlockPos> tables) implements CustomPacketPayload {
    public static final Type<SpecialTablesPayload> TYPE = new Type<>(ModInfo.id("special_tables"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SpecialTablesPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.tables.size());
                for (BlockPos pos : payload.tables) {
                    buf.writeInt(pos.getX());
                    buf.writeInt(pos.getY());
                    buf.writeInt(pos.getZ());
                }
            },
            buf -> {
                int count = Math.min(buf.readVarInt(), 256);
                List<BlockPos> tables = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    tables.add(new BlockPos(buf.readInt(), buf.readInt(), buf.readInt()));
                }
                return new SpecialTablesPayload(tables);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
