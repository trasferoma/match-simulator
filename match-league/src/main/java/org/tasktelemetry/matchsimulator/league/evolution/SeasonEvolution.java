package org.tasktelemetry.matchsimulator.league.evolution;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.model.Season;

public record SeasonEvolution(Season season, RosterEvolution userRosterEvolution, List<Transfer> userSales) {

    private static final RosterEvolution NO_USER_ROSTER = null;
    private static final List<Transfer> NO_SALES = List.of();

    public SeasonEvolution {
        Objects.requireNonNull(season, "evolution season must not be null");
        Objects.requireNonNull(userSales, "evolution user sales must not be null");
        userSales = List.copyOf(userSales);
    }

    public SeasonEvolution(Season season, RosterEvolution userRosterEvolution) {
        this(season, userRosterEvolution, NO_SALES);
    }

    public SeasonEvolution(Season season) {
        this(season, NO_USER_ROSTER);
    }

    public Optional<RosterEvolution> userRoster() {
        return Optional.ofNullable(userRosterEvolution);
    }
}
