package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.MatchTallies;

public record SimulatedFixture(
        MatchResult result, List<TeamIncident> incidents, MatchRatings ratings, MatchTallies tallies) {

    private static final MatchRatings NO_RATINGS = new MatchRatings(List.of(), List.of());
    private static final MatchTallies NO_TALLIES = MatchTallies.none();

    public SimulatedFixture {
        Objects.requireNonNull(result, "simulated fixture result must not be null");
        Objects.requireNonNull(incidents, "simulated fixture incidents must not be null");
        Objects.requireNonNull(ratings, "simulated fixture ratings must not be null");
        Objects.requireNonNull(tallies, "simulated fixture tallies must not be null");
        incidents = List.copyOf(incidents);
    }

    public SimulatedFixture(MatchResult result, List<TeamIncident> incidents, MatchRatings ratings) {
        this(result, incidents, ratings, NO_TALLIES);
    }

    public SimulatedFixture(MatchResult result, List<TeamIncident> incidents) {
        this(result, incidents, NO_RATINGS, NO_TALLIES);
    }
}
