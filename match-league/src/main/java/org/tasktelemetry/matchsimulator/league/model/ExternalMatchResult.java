package org.tasktelemetry.matchsimulator.league.model;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;

public record ExternalMatchResult(
        String home, String away, int homeGoals, int awayGoals, List<TeamIncident> incidents,
        MatchRatings ratings) {

    private static final List<TeamIncident> NO_INCIDENTS = List.of();
    private static final MatchRatings NO_RATINGS = new MatchRatings(List.of(), List.of());

    public ExternalMatchResult {
        Objects.requireNonNull(home, "external result home must not be null");
        Objects.requireNonNull(away, "external result away must not be null");
        Objects.requireNonNull(incidents, "external result incidents must not be null");
        Objects.requireNonNull(ratings, "external result ratings must not be null");
        incidents = List.copyOf(incidents);
    }

    public ExternalMatchResult(
            String home, String away, int homeGoals, int awayGoals, List<TeamIncident> incidents) {
        this(home, away, homeGoals, awayGoals, incidents, NO_RATINGS);
    }

    public ExternalMatchResult(String home, String away, int homeGoals, int awayGoals) {
        this(home, away, homeGoals, awayGoals, NO_INCIDENTS, NO_RATINGS);
    }
}
