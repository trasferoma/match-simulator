package org.tasktelemetry.matchsimulator.league.evolution;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.model.Season;

public record SeasonEvolution(Season season, RosterEvolution userRosterEvolution) {

    private static final RosterEvolution NO_USER_ROSTER = null;

    public SeasonEvolution {
        Objects.requireNonNull(season, "evolution season must not be null");
    }

    public SeasonEvolution(Season season) {
        this(season, NO_USER_ROSTER);
    }

    public Optional<RosterEvolution> userRoster() {
        return Optional.ofNullable(userRosterEvolution);
    }
}
