package org.tasktelemetry.matchsimulator.league.model;

import java.util.Objects;

public record ExternalMatchResult(String home, String away, int homeGoals, int awayGoals) {

    public ExternalMatchResult {
        Objects.requireNonNull(home, "external result home must not be null");
        Objects.requireNonNull(away, "external result away must not be null");
    }
}
