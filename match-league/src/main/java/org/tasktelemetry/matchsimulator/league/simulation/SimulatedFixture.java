package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;

public record SimulatedFixture(MatchResult result, List<TeamIncident> incidents) {

    public SimulatedFixture {
        Objects.requireNonNull(result, "simulated fixture result must not be null");
        Objects.requireNonNull(incidents, "simulated fixture incidents must not be null");
        incidents = List.copyOf(incidents);
    }
}
