package me.stellarletter.enchants.xp;

import me.stellarletter.enchants.network.CrimsonNetworking;
import me.stellarletter.enchants.paper.PaperPlayerData;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.NamespacedKey;

/**
 * Per-player crimson experience. Mirrors the vanilla experience level/progress model but is fully
 * independent from vanilla experience and never pays Mending repairs.
 */
public final class CrimsonXpManager {
    private static final NamespacedKey KEY = PaperPlayerData.key("crimson_xp");

    private CrimsonXpManager() {
    }

    public static CrimsonXpData get(ServerPlayer player) {
        return PaperPlayerData.get(player, KEY, CrimsonXpData.CODEC, CrimsonXpData.EMPTY);
    }

    public static void set(ServerPlayer player, CrimsonXpData data) {
        PaperPlayerData.set(player, KEY, CrimsonXpData.CODEC, data);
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

    /**
     * Adds points without changing the HUD unlock state. Used by admin commands and other
     * internal grants; only actually absorbing a crimson orb unlocks the bar.
     */
    public static void addPoints(ServerPlayer player, int points) {
        addPointsInternal(player, points, false);
    }

    /** Adds points picked up from a crimson orb and unlocks the crimson HUD on first absorption. */
    public static void absorbPoints(ServerPlayer player, int points) {
        addPointsInternal(player, points, true);
    }

    private static void addPointsInternal(ServerPlayer player, int points, boolean unlock) {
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
        set(player, new CrimsonXpData(level, (float) progress, data.absorbed() || unlock));
    }

    /** Total point value represented by a level/progress pair, using the vanilla curve. */
    public static long totalPoints(CrimsonXpData data) {
        int level = Math.max(0, data.level());
        long total = 0L;

        long toFifteen = Math.min(level, 15);
        total += 7L * toFifteen + toFifteen * (toFifteen - 1L);

        long fromFifteen = Math.max(0L, Math.min(level, 30) - 15L);
        total += 37L * fromFifteen + 5L * fromFifteen * (fromFifteen - 1L) / 2L;

        if (level > 30) {
            long fromThirty = level - 30L;
            total += 112L * fromThirty + 9L * fromThirty * (fromThirty - 1L) / 2L;
        }

        float progress = Math.max(0.0F, Math.min(1.0F, data.progress()));
        total += Math.round(progress * pointsForNextLevel(level));
        return total;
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
        set(player, data.withLevel(Math.max(0, level)).withProgress(0.0F));
    }

    /** Adds/removes whole levels; mainly for admin commands. */
    public static void addLevels(ServerPlayer player, int levels) {
        CrimsonXpData data = get(player);
        set(player, data.withLevel(Math.max(0, data.level() + levels)));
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
