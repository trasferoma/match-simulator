package org.tasktelemetry.matchsimulator.league.availability;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.summary.MatchIncident;

public record TeamIncident(String teamName, MatchIncident incident) {

    public TeamIncident {
        Objects.requireNonNull(teamName, "incident team name must not be null");
        Objects.requireNonNull(incident, "incident must not be null");
    }
}
