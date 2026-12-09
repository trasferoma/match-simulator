package org.tasktelemetry.matchsimulator.league.model;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;

public record ExternalMatchResult(
        String home, String away, int homeGoals, int awayGoals, List<TeamIncident> incidents) {

    private static final List<TeamIncident> NO_INCIDENTS = List.of();

    public ExternalMatchResult {
        Objects.requireNonNull(home, "external result home must not be null");
        Objects.requireNonNull(away, "external result away must not be null");
        Objects.requireNonNull(incidents, "external result incidents must not be null");
        incidents = List.copyOf(incidents);
    }

    public ExternalMatchResult(String home, String away, int homeGoals, int awayGoals) {
        this(home, away, homeGoals, awayGoals, NO_INCIDENTS);
    }
}
