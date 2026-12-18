package me.stellarletter.enchants.xp;

import me.stellarletter.enchants.config.ModConfig;
import me.stellarletter.enchants.network.CrimsonNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.Optional;

/**
 * Scoreboard fallback for clients without the mod. The objective is displayed through the white
 * team display slot so only players in our viewer team (eligible, no-mod players) see it.
 */
public final class CrimsonScoreboard {
    private static final String OBJECTIVE_NAME = "rtl_crimson";
    private static final String TEAM_NAME = "rtl_crimson";

    private CrimsonScoreboard() {
    }

    public static void update(ServerPlayer player) {
        ServerScoreboard scoreboard = player.level().getScoreboard();
        if (scoreboard == null) {
            return;
        }
        Objective objective = scoreboard.getObjective(OBJECTIVE_NAME);
        if (objective == null) {
            objective = scoreboard.addObjective(
                    OBJECTIVE_NAME,
                    ObjectiveCriteria.DUMMY,
                    Component.literal("猩红经验"),
                    ObjectiveCriteria.RenderType.INTEGER,
                    false,
                    null
            );
            scoreboard.setDisplayObjective(DisplaySlot.TEAM_WHITE, objective);
        }
        PlayerTeam team = scoreboard.getPlayerTeam(TEAM_NAME);
        if (team == null) {
            team = scoreboard.addPlayerTeam(TEAM_NAME);
            team.setColor(Optional.of(TeamColor.WHITE));
        }

        CrimsonXpData data = CrimsonXpManager.get(player);
        boolean show = ModConfig.scoreboardFallback
                && data.absorbed()
                && !CrimsonNetworking.hasModClient(player);
        String playerName = player.getScoreboardName();
        PlayerTeam currentTeam = scoreboard.getPlayerTeam(playerName);

        if (show) {
            if (currentTeam == null) {
                scoreboard.addPlayerToTeam(playerName, team);
            }
            scoreboard.getOrCreatePlayerScore(
                    net.minecraft.world.scores.ScoreHolder.forNameOnly(playerName),
                    objective
            ).set(data.level());
        } else if (currentTeam == team) {
            scoreboard.removePlayerFromTeam(playerName, team);
        }
    }
}
