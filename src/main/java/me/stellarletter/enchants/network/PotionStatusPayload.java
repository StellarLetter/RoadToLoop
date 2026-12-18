package me.stellarletter.enchants.network;

import me.stellarletter.enchants.ModInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * 同步给装了模组的客户端的自定义药水状态（种类序号 + 剩余刻数），供 HUD / 背包效果栏显示，
 * 以及伪翼药水在客户端判断能否开始滑翔。
 */
public record PotionStatusPayload(List<Entry> entries) implements CustomPacketPayload {
    public static final Type<PotionStatusPayload> TYPE = new Type<>(ModInfo.id("potion_status"));

    private static final int MAX_ENTRIES = 64;

    public record Entry(int kind, int ticks) {
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, PotionStatusPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.entries.size());
                for (Entry entry : payload.entries) {
                    buf.writeVarInt(entry.kind());
                    buf.writeVarInt(entry.ticks());
                }
            },
            buf -> {
                int count = buf.readVarInt();
                if (count < 0 || count > MAX_ENTRIES) {
                    throw new IllegalArgumentException("Invalid potion status entry count: " + count);
                }
                List<Entry> entries = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    entries.add(new Entry(buf.readVarInt(), buf.readVarInt()));
                }
                return new PotionStatusPayload(entries);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
