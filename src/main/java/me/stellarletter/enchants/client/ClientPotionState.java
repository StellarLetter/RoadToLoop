package me.stellarletter.enchants.client;

import me.stellarletter.enchants.network.PotionStatusPayload;
import me.stellarletter.enchants.potion.PotionKind;

import java.util.ArrayList;
import java.util.List;

/**
 * 客户端缓存的当前玩家自定义药水状态（只含会在 HUD 显示的种类）。
 */
public final class ClientPotionState {
    public record Entry(PotionKind kind, int ticks) {
    }

    private static volatile List<Entry> entries = List.of();

    private ClientPotionState() {
    }

    public static void set(PotionStatusPayload payload) {
        List<Entry> next = new ArrayList<>();
        PotionKind[] kinds = PotionKind.values();
        for (PotionStatusPayload.Entry entry : payload.entries()) {
            if (entry.kind() < 0 || entry.kind() >= kinds.length) {
                continue;
            }
            PotionKind kind = kinds[entry.kind()];
            if (kind.hasMarker() && entry.ticks() > 0) {
                next.add(new Entry(kind, entry.ticks()));
            }
        }
        entries = List.copyOf(next);
    }

    public static void clear() {
        entries = List.of();
    }

    public static List<Entry> entries() {
        return entries;
    }

    public static boolean has(PotionKind kind) {
        for (Entry entry : entries) {
            if (entry.kind() == kind) {
                return true;
            }
        }
        return false;
    }
}
