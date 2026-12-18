package com.roadtoloop.enchants.client;

import net.minecraft.core.BlockPos;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ClientShelfState {
    private static volatile Set<BlockPos> specialTables = Set.of();

    private ClientShelfState() {
    }

    public static void setTables(List<BlockPos> tables) {
        specialTables = Set.copyOf(new HashSet<>(tables));
    }

    public static boolean isNearSpecialTable(double x, double y, double z) {
        for (BlockPos pos : specialTables) {
            if (Math.abs(x - (pos.getX() + 0.5D)) <= 3.0D
                    && Math.abs(z - (pos.getZ() + 0.5D)) <= 3.0D
                    && y >= pos.getY() - 1.0D
                    && y <= pos.getY() + 4.0D) {
                return true;
            }
        }
        return false;
    }

    public static void clear() {
        specialTables = Set.of();
    }
}
