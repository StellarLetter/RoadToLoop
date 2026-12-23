package me.stellarletter.enchants.xp;

import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.network.CrimsonNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.Optional;

/**
 * Scoreboard fallback for clients without the mod. The objective is displayed through the white
 * team display slot so only players in our viewer team (eligible, no-mod players) see it.
 * The same sidebar also carries the custom potion status lines (see {@link PotionScoreboard}).
 */
public final class CrimsonScoreboard {
    private static final String OBJECTIVE_NAME = "rtl_crimson";
    private static final String TEAM_NAME = "rtl_crimson";
    /** 侧边栏猩红等级行的提示文字（显示在数值左侧，代替用户名）。 */
    private static final String CRIMSON_LEVEL_LABEL = "猩红经验等级";

    private CrimsonScoreboard() {
    }

    public static Objective ensureObjective(ServerScoreboard scoreboard) {
        Objective objective = scoreboard.getObjective(OBJECTIVE_NAME);
        if (objective == null) {
            objective = scoreboard.addObjective(
                    OBJECTIVE_NAME,
                    ObjectiveCriteria.DUMMY,
                    Component.literal("朔望之路"),
                    ObjectiveCriteria.RenderType.INTEGER,
                    false,
                    null
            );
            scoreboard.setDisplayObjective(DisplaySlot.TEAM_WHITE, objective);
        }
        return objective;
    }

    public static PlayerTeam ensureTeam(ServerScoreboard scoreboard) {
        PlayerTeam team = scoreboard.getPlayerTeam(TEAM_NAME);
        if (team == null) {
            team = scoreboard.addPlayerTeam(TEAM_NAME);
            team.setColor(Optional.of(TeamColor.WHITE));
        }
        return team;
    }

    public static void update(ServerPlayer player) {
        ServerScoreboard scoreboard = player.level().getScoreboard();
        if (scoreboard == null) {
            return;
        }
        Objective objective = ensureObjective(scoreboard);
        PlayerTeam team = ensureTeam(scoreboard);

        CrimsonXpData data = CrimsonXpManager.get(player);
        boolean show = ModConfig.scoreboardFallback
                && data.absorbed()
                && !CrimsonNetworking.hasModClient(player);
        String playerName = player.getScoreboardName();
        // getPlayerTeam(String) 按队伍名查询，按玩家名要使用 getPlayersTeam。
        PlayerTeam currentTeam = scoreboard.getPlayersTeam(playerName);

        if (show) {
            if (currentTeam == null) {
                scoreboard.addPlayerToTeam(playerName, team);
            }
            scoreboard.getOrCreatePlayerScore(
                    ScoreHolder.forNameOnly(CRIMSON_LEVEL_LABEL),
                    objective
            ).set(data.level());
        } else {
            // 未解锁或已有 mod 客户端时，不能残留猩红等级行（旧版以玩家名为键的那行也一并清掉）。
            if (currentTeam == team) {
                scoreboard.removePlayerFromTeam(playerName, team);
            }
            scoreboard.resetSinglePlayerScore(ScoreHolder.forNameOnly(CRIMSON_LEVEL_LABEL), objective);
            scoreboard.resetSinglePlayerScore(ScoreHolder.forNameOnly(playerName), objective);
        }
    }
}
