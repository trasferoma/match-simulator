package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record StandingsLineView(
        int position,
        String teamName,
        int played,
        int wins,
        int draws,
        int losses,
        int goalsFor,
        int goalsAgainst,
        int points,
        boolean userTeam,
        boolean tracked) {

    public StandingsLineView {
        Objects.requireNonNull(teamName, "standings line team name must not be null");
    }
}
