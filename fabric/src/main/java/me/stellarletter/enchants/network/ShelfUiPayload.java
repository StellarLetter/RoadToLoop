package me.stellarletter.enchants.network;

import me.stellarletter.enchants.ModInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent after opening the vanilla chest menu to modded clients only. The client replaces the
 * chest screen with the furnace-like shelf screen without registering a new menu type (menu
 * types are synced to every client and would break no-mod compatibility).
 */
public record ShelfUiPayload(int containerId) implements CustomPacketPayload {
    public static final Type<ShelfUiPayload> TYPE = new Type<>(ModInfo.id("shelf_ui"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ShelfUiPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeVarInt(payload.containerId),
            buf -> new ShelfUiPayload(buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
