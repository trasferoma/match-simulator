package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record CupTieView(
        String homeTeam,
        String awayTeam,
        int homeGoals,
        int awayGoals,
        String shootoutLine,
        String winner,
        boolean userTie) {

    public CupTieView {
        Objects.requireNonNull(homeTeam, "cup tie view home team must not be null");
        Objects.requireNonNull(awayTeam, "cup tie view away team must not be null");
        Objects.requireNonNull(shootoutLine, "cup tie view shootout line must not be null");
        Objects.requireNonNull(winner, "cup tie view winner must not be null");
    }
}
