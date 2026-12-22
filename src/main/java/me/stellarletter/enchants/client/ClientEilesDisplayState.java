package me.stellarletter.enchants.client;

import me.stellarletter.enchants.anvil.EilesAnvilBlocks;
import me.stellarletter.enchants.network.EilesDisplayPayload;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Client-side tracking of the Eiles anvil fake block positions.
 *
 * <p>The server sends real block updates for positions that are currently displayed (for example the
 * vanilla re-send of the clicked block and its neighbours after a block interaction). The client mod
 * intercepts those updates for positions in {@link #displayed} and keeps them in {@link #pending}.
 * When the next {@code eiles_display} payload arrives, positions that are no longer displayed get
 * their buffered real state applied; positions that are still displayed simply discard the buffered
 * update and keep the fake state. Clients without the mod never have a display set and are untouched.
 */
public final class ClientEilesDisplayState {
    private static ClientLevel level;
    private static Set<BlockPos> displayed = Set.of();
    private static final Map<BlockPos, BlockState> pending = new HashMap<>();

    private ClientEilesDisplayState() {
    }

    public static boolean isDisplayed(BlockPos pos) {
        return displayed.contains(pos);
    }

    /** Intercepted real block update for a displayed position; resolved by the next payload. */
    public static void deferBlockUpdate(BlockPos pos, BlockState state) {
        pending.put(pos.immutable(), state);
    }

    public static void onPayload(ClientLevel payloadLevel, List<EilesDisplayPayload.Entry> entries) {
        if (level != payloadLevel) {
            // World / dimension change: the previous display set and buffered updates no longer apply.
            level = payloadLevel;
            displayed = Set.of();
            pending.clear();
        }
        Set<BlockPos> next = new HashSet<>();
        for (EilesDisplayPayload.Entry entry : entries) {
            next.add(entry.pos());
        }
        // Block updates intercepted for the old set: apply them only if the position is no longer
        // displayed; updates for still-displayed positions are dropped.
        Iterator<Map.Entry<BlockPos, BlockState>> iterator = pending.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, BlockState> update = iterator.next();
            iterator.remove();
            if (!next.contains(update.getKey())) {
                payloadLevel.setServerVerifiedBlockState(update.getKey(), update.getValue(), 19);
            }
        }
        displayed = Set.copyOf(next);
        for (EilesDisplayPayload.Entry entry : entries) {
            payloadLevel.setServerVerifiedBlockState(entry.pos(), EilesAnvilBlocks.state(entry.part()), 19);
        }
    }

    public static void clear() {
        level = null;
        displayed = Set.of();
        pending.clear();
    }
}
