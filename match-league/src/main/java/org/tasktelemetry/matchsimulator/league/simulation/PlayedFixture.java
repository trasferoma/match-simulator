package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.summary.MatchSummary;

record PlayedFixture(SimulatedFixture fixture, MatchSummary summary) {

    PlayedFixture {
        Objects.requireNonNull(fixture, "played fixture must not be null");
        Objects.requireNonNull(summary, "played fixture summary must not be null");
    }
}
