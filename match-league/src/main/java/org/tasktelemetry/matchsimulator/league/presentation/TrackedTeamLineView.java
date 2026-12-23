package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record TrackedTeamLineView(String teamName, TrackedOutcome outcome, String outcomeLabel, String score,
        String standing) {

    public TrackedTeamLineView {
        Objects.requireNonNull(teamName, "tracked team name must not be null");
        Objects.requireNonNull(outcome, "tracked team outcome must not be null");
        Objects.requireNonNull(outcomeLabel, "tracked team outcome label must not be null");
        Objects.requireNonNull(score, "tracked team score must not be null");
        Objects.requireNonNull(standing, "tracked team standing must not be null");
    }
}
