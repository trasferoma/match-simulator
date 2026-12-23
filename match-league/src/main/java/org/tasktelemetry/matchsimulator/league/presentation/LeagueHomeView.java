package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record LeagueHomeView(
        String teamName,
        String roundHeading,
        String nextMatchLine,
        boolean seasonOver,
        String lineupLine,
        boolean lineupReady,
        String cupLine,
        String standingsLine,
        boolean hasCup,
        String opponentName,
        String objectiveLine,
        boolean nextMatchIsCup) {

    public LeagueHomeView {
        Objects.requireNonNull(teamName, "home view team name must not be null");
        Objects.requireNonNull(roundHeading, "home view round heading must not be null");
        Objects.requireNonNull(nextMatchLine, "home view next match line must not be null");
        Objects.requireNonNull(lineupLine, "home view lineup line must not be null");
        Objects.requireNonNull(cupLine, "home view cup line must not be null");
        Objects.requireNonNull(standingsLine, "home view standings line must not be null");
        Objects.requireNonNull(opponentName, "home view opponent name must not be null");
        Objects.requireNonNull(objectiveLine, "home view objective line must not be null");
    }
}
