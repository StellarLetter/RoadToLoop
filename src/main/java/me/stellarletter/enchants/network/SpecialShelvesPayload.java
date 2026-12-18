package me.stellarletter.enchants.network;

import me.stellarletter.enchants.ModInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * Positions of the special shelves (vanilla bookshelves holding a special book and valid for an
 * enchanting table) near the receiving player. The client uses the exact shelf position only to
 * choose the colour of the glyphs that fly from that shelf to the table.
 */
public record SpecialShelvesPayload(List<BlockPos> shelves) implements CustomPacketPayload {
    public static final Type<SpecialShelvesPayload> TYPE = new Type<>(ModInfo.id("special_shelves"));

    /** Upper bound on decoded entries, guarding the client against a malformed packet. */
    public static final int MAX_SHELVES = 1024;

    public static final StreamCodec<RegistryFriendlyByteBuf, SpecialShelvesPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.shelves.size());
                for (BlockPos pos : payload.shelves) {
                    buf.writeInt(pos.getX());
                    buf.writeInt(pos.getY());
                    buf.writeInt(pos.getZ());
                }
            },
            buf -> {
                int count = Math.min(buf.readVarInt(), MAX_SHELVES);
                List<BlockPos> shelves = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    shelves.add(new BlockPos(buf.readInt(), buf.readInt(), buf.readInt()));
                }
                return new SpecialShelvesPayload(shelves);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
