package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public record MarketSeasonFigures(long seed, int seasonNumber, List<ClubMarketRow> clubs, MarketFlow flow) {

    public MarketSeasonFigures {
        Objects.requireNonNull(clubs, "clubs must not be null");
        Objects.requireNonNull(flow, "flow must not be null");
        clubs = List.copyOf(clubs);
    }

    public Set<String> promotedTeams() {
        return clubs.stream()
                .filter(ClubMarketRow::isPromotion)
                .map(ClubMarketRow::teamName)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
