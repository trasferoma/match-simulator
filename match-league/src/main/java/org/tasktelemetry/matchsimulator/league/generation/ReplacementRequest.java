package org.tasktelemetry.matchsimulator.league.generation;

import java.util.Objects;

public record ReplacementRequest(String teamName, long seed) {

    public ReplacementRequest {
        Objects.requireNonNull(teamName, "team name must not be null");
    }
}
