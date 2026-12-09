package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;

public record InstantCupTurn(CupTie userTie, MatchSummary userSummary) {

    public InstantCupTurn {
        Objects.requireNonNull(userTie, "instant cup turn user tie must not be null");
        Objects.requireNonNull(userSummary, "instant cup turn user summary must not be null");
    }
}
