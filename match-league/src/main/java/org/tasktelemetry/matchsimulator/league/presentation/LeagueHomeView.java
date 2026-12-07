package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record LeagueHomeView(String teamName, String roundHeading, String nextMatchLine, boolean seasonOver) {

    public LeagueHomeView {
        Objects.requireNonNull(teamName, "home view team name must not be null");
        Objects.requireNonNull(roundHeading, "home view round heading must not be null");
        Objects.requireNonNull(nextMatchLine, "home view next match line must not be null");
    }
}
