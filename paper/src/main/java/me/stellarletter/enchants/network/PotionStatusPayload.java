package me.stellarletter.enchants.network;

import java.util.List;

public record PotionStatusPayload(List<Entry> entries) {
    public record Entry(int kind, int ticks) {
    }
}
