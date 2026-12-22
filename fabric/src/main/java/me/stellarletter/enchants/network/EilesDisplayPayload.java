package me.stellarletter.enchants.network;

import me.stellarletter.enchants.ModInfo;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * 只发给装了模组的客户端的“假方块”显示状态。
 *
 * <p>服务端的世界里只有原版回退方块（铁砧 + 岩浆块）；显示方块只在客户端注册，
 * 所以这个包让客户端按自己的方块注册表把指定位置设置成伊莱斯砧的显示状态。
 * 无 mod 客户端永远不会收到这个包，也不会在 registry sync 中看到新方块。</p>
 */
public record EilesDisplayPayload(List<Entry> entries) implements CustomPacketPayload {
    public static final Type<EilesDisplayPayload> TYPE = new Type<>(ModInfo.id("eiles_display"));
    private static final int MAX_ENTRIES = 4096;

    public record Entry(BlockPos pos, int part) {
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, EilesDisplayPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.entries.size());
                for (Entry entry : payload.entries) {
                    buf.writeBlockPos(entry.pos());
                    buf.writeVarInt(entry.part());
                }
            },
            buf -> {
                int count = buf.readVarInt();
                if (count < 0 || count > MAX_ENTRIES) {
                    throw new IllegalArgumentException("Invalid Eiles display entry count: " + count);
                }
                List<Entry> entries = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    BlockPos pos = buf.readBlockPos();
                    int part = buf.readVarInt();
                    if (part < 0 || part > 2) {
                        throw new IllegalArgumentException("Invalid Eiles display part: " + part);
                    }
                    entries.add(new Entry(pos, part));
                }
                return new EilesDisplayPayload(List.copyOf(entries));
            }
    );

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(TYPE, STREAM_CODEC);
    }

    /** Whether the client registered this payload channel (Fabric server-side check). */
    public static boolean canSend(net.minecraft.server.level.ServerPlayer player) {
        return net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(player, TYPE);
    }

    public static void send(net.minecraft.server.level.ServerPlayer player, java.util.List<Entry> entries) {
        if (canSend(player)) {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(
                    player, new EilesDisplayPayload(java.util.List.copyOf(entries)));
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
