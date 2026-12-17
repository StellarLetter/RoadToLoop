package com.cosmos.enchants.xp;

import com.cosmos.enchants.network.CrimsonNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * Per-player crimson experience. Mirrors the vanilla experience level/progress model but is fully
 * independent from vanilla experience and never pays Mending repairs.
 */
public final class CrimsonXpManager {
    private CrimsonXpManager() {
    }

    public static CrimsonXpData get(ServerPlayer player) {
        return player.getAttachedOrCreate(ModAttachments.CRIMSON_XP);
    }

    public static void set(ServerPlayer player, CrimsonXpData data) {
        player.setAttached(ModAttachments.CRIMSON_XP, data);
        sync(player);
    }

    /** Same points-per-level curve as vanilla. */
    public static int pointsForNextLevel(int level) {
        if (level >= 30) {
            return 112 + (level - 30) * 9;
        }
        if (level >= 15) {
            return 37 + (level - 15) * 5;
        }
        return 7 + level * 2;
    }

    public static boolean canAfford(ServerPlayer player, int levels) {
        return levels <= 0 || get(player).level() >= levels;
    }

    public static void addPoints(ServerPlayer player, int points) {
        if (points <= 0) {
            return;
        }
        CrimsonXpData data = get(player);
        int level = data.level();
        double progress = data.progress() + (double) points / pointsForNextLevel(level);
        while (progress >= 1.0D) {
            progress -= 1.0D;
            level++;
        }
        set(player, new CrimsonXpData(level, (float) progress, true));
    }

    public static boolean spendLevels(ServerPlayer player, int levels) {
        if (levels < 0) {
            return false;
        }
        CrimsonXpData data = get(player);
        if (levels > 0 && data.level() < levels) {
            return false;
        }
        if (levels > 0) {
            set(player, data.withLevel(data.level() - levels));
        }
        return true;
    }

    public static void setLevel(ServerPlayer player, int level) {
        CrimsonXpData data = get(player);
        set(player, data.withLevel(Math.max(0, level)).withProgress(0.0F).withAbsorbed(true));
    }

    /** Adds/removes whole levels; mainly for admin commands. */
    public static void addLevels(ServerPlayer player, int levels) {
        CrimsonXpData data = get(player);
        set(player, data.withLevel(Math.max(0, data.level() + levels)).withAbsorbed(true));
    }

    public static void setAbsorbed(ServerPlayer player, boolean absorbed) {
        CrimsonXpData data = get(player);
        set(player, data.withAbsorbed(absorbed));
    }

    public static void refresh(ServerPlayer player) {
        CrimsonNetworking.send(player, get(player));
        CrimsonScoreboard.update(player);
    }

    private static void sync(ServerPlayer player) {
        refresh(player);
    }
}
