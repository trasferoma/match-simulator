package org.tasktelemetry.matchsimulator.league;

import java.util.List;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public final class NumberedTeams {

    private static final int FIRST_ID = 1;

    private NumberedTeams() {
    }

    public static LeagueTeam numbered(Squad squad) {
        return numbered(squad, TeamTier.MEDIUM, FIRST_ID);
    }

    public static LeagueTeam numbered(Squad squad, TeamTier tier, int firstId) {
        int playerCount = squad.players().size();
        List<PlayerId> ids = IntStream.range(0, playerCount)
                .mapToObj(position -> PlayerId.of(firstId + position))
                .toList();
        return new LeagueTeam(squad, tier, ids);
    }

    public static PlayerId idOf(LeagueTeam team, Player player) {
        return team.idOf(player.name());
    }

    public static Absences absentUntilRound(LeagueTeam team, Absence absence, List<Player> absent) {
        Absences absences = Absences.none();
        for (Player player : absent) {
            absences = absences.with(idOf(team, player), absence);
        }
        return absences;
    }
}
