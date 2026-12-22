package me.stellarletter.enchants.client;

import me.stellarletter.enchants.cost.CostKind;
import me.stellarletter.enchants.network.CostStatusPayload;

import java.util.HashSet;
import java.util.Set;

/** 客户端缓存的当前玩家永久代价状态（仅用于本地行为，如禁止疾跑）。 */
public final class ClientCostState {
    private static volatile Set<CostKind> active = Set.of();

    private ClientCostState() {
    }

    public static void set(CostStatusPayload payload) {
        Set<CostKind> next = new HashSet<>();
        CostKind[] kinds = CostKind.values();
        for (CostStatusPayload.Entry entry : payload.entries()) {
            if (entry.kind() >= 0 && entry.kind() < kinds.length && entry.level() > 0) {
                next.add(kinds[entry.kind()]);
            }
        }
        active = Set.copyOf(next);
    }

    public static void clear() {
        active = Set.of();
    }

    public static boolean has(CostKind kind) {
        return active.contains(kind);
    }
}
