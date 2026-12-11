package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public record GroupObjectives(long seed, String groupId, List<TeamObjectives> teams) {

    private static final String HEADER = "obiettivi di tutta la lega, seme %d, girone %s: %d squadre; traguardo di"
            + " classifica uguale al girone: %d; traguardo di coppa al turno 1: %d; traguardo di coppa vittoria:"
            + " %d%n";

    public GroupObjectives {
        Objects.requireNonNull(groupId, "group id must not be null");
        Objects.requireNonNull(teams, "teams must not be null");
        teams = List.copyOf(teams);
    }

    public long standingsTargetIsWholeGroupCount() {
        return teams.stream()
                .filter(TeamObjectives::standingsTargetIsWholeGroup)
                .count();
    }

    public long cupTargetIsFirstTurnCount() {
        return teams.stream()
                .filter(TeamObjectives::cupTargetIsFirstTurn)
                .count();
    }

    public long cupTargetIsWinCount() {
        return teams.stream()
                .filter(TeamObjectives::cupTargetIsWin)
                .count();
    }

    public String render() {
        long wholeGroupCount = standingsTargetIsWholeGroupCount();
        long firstTurnCount = cupTargetIsFirstTurnCount();
        long winCount = cupTargetIsWinCount();
        int teamCount = teams.size();
        String header = String.format(Locale.ROOT, HEADER, seed, groupId, teamCount, wholeGroupCount,
                firstTurnCount, winCount);
        StringBuilder text = new StringBuilder(header);
        for (TeamObjectives team : teams) {
            String teamText = team.render();
            text.append(teamText);
        }
        return text.toString();
    }
}
