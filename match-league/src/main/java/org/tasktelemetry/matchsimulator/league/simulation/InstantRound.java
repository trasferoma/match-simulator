package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;

public record InstantRound(MatchResult userResult, MatchSummary userSummary) {

    public InstantRound {
        Objects.requireNonNull(userResult, "instant round user result must not be null");
        Objects.requireNonNull(userSummary, "instant round user summary must not be null");
    }
}
