package me.stellarletter.enchants.network;

import java.util.List;

public record CostStatusPayload(List<Entry> entries) {
    public record Entry(int kind, int level) {
    }
}
