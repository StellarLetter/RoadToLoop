package me.stellarletter.enchants.potion;

import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.cost.CostKind;
import me.stellarletter.enchants.cost.CostStatusManager;
import me.stellarletter.enchants.network.CrimsonNetworking;
import me.stellarletter.enchants.xp.CrimsonScoreboard;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 没装模组的客户端：自定义药水状态显示在计分板侧栏（与猩红经验共用同一个目标）。
 * 每条线是“玩家名 效果名 剩余时间”，分数 = 剩余秒数。装了模组的客户端不显示（走 HUD）。
 */
public final class PotionScoreboard {
    private static final List<PotionKind> SHOWN = List.of(
            PotionKind.REACH, PotionKind.FAKE_WINGS, PotionKind.DANGER, PotionKind.PEACE, PotionKind.MARK);
    private static final Map<UUID, List<String>> LINES = new HashMap<>();

    private PotionScoreboard() {
    }

    public static boolean hasDisplayStatus(ServerPlayer player) {
        PotionStatusData data = PotionStatusManager.get(player);
        for (PotionKind kind : SHOWN) {
            if (data.remaining(kind) > 0) {
                return true;
            }
        }
        // 无 mod 且带“沉重”的玩家需要在计分板看到服务器真实饱食度。
        return CostStatusManager.has(player, CostKind.HEAVINESS);
    }

    public static void update(ServerPlayer player) {
        ServerScoreboard scoreboard = player.level().getScoreboard();
        if (scoreboard == null) {
            return;
        }
        UUID uuid = player.getUUID();
        Objective objective = scoreboard.getObjective("rtl_crimson");
        List<String> old = LINES.remove(uuid);
        if (old != null && objective != null) {
            for (String label : old) {
                scoreboard.resetSinglePlayerScore(ScoreHolder.forNameOnly(label), objective);
            }
        }
        boolean show = ModConfig.potionScoreboardFallback
                && !CrimsonNetworking.hasModClient(player)
                && hasDisplayStatus(player);
        if (!show) {
            return;
        }
        objective = CrimsonScoreboard.ensureObjective(scoreboard);
        PotionStatusData data = PotionStatusManager.get(player);
        String playerName = player.getScoreboardName();
        List<String> labels = new ArrayList<>();
        for (PotionKind kind : SHOWN) {
            int ticks = data.remaining(kind);
            if (ticks <= 0) {
                continue;
            }
            int seconds = Math.max(1, (ticks + 19) / 20);
            String label = playerName + " " + kind.zhName() + " " + formatSeconds(seconds);
            scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly(label), objective).set(seconds);
            labels.add(label);
        }
        // 沉重：下发给无 mod 客户端的饱食度被人为压低，这里显示服务器真实饱食度。
        if (CostStatusManager.has(player, CostKind.HEAVINESS)) {
            String label = playerName + " 饱食度";
            scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly(label), objective)
                    .set(player.getFoodData().getFoodLevel());
            labels.add(label);
        }
        LINES.put(uuid, labels);
    }

    private static String formatSeconds(int seconds) {
        return (seconds / 60) + ":" + String.format("%02d", seconds % 60);
    }
}
