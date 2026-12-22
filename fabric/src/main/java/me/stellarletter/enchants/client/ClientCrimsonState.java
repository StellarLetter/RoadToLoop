package me.stellarletter.enchants.client;

import me.stellarletter.enchants.network.CrimsonSyncPayload;

public final class ClientCrimsonState {
    private static volatile int level;
    private static volatile float progress;
    private static volatile boolean absorbed;

    private ClientCrimsonState() {
    }

    public static void set(CrimsonSyncPayload payload) {
        level = payload.level();
        progress = payload.progress();
        absorbed = payload.absorbed();
    }

    public static int level() {
        return level;
    }

    public static float progress() {
        return progress;
    }

    public static boolean absorbed() {
        return absorbed;
    }
}
