package me.stellarletter.enchants.network;

import me.stellarletter.enchants.ModInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * 同步给装了模组的客户端的永久代价状态（种类序号 + 等级）。
 * 目前客户端只用它判断“沉重”以禁止本地疾跑；无 mod 客户端收不到这个 payload。
 */
public record CostStatusPayload(List<Entry> entries) implements CustomPacketPayload {
    public static final Type<CostStatusPayload> TYPE = new Type<>(ModInfo.id("cost_status"));
    private static final int MAX_ENTRIES = 64;

    public record Entry(int kind, int level) {
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, CostStatusPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.entries.size());
                for (Entry entry : payload.entries) {
                    buf.writeVarInt(entry.kind());
                    buf.writeVarInt(entry.level());
                }
            },
            buf -> {
                int count = buf.readVarInt();
                if (count < 0 || count > MAX_ENTRIES) {
                    throw new IllegalArgumentException("Invalid cost status entry count: " + count);
                }
                List<Entry> entries = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    entries.add(new Entry(buf.readVarInt(), buf.readVarInt()));
                }
                return new CostStatusPayload(List.copyOf(entries));
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
