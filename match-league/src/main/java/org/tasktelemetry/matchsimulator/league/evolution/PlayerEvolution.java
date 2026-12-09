package org.tasktelemetry.matchsimulator.league.evolution;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;

public record PlayerEvolution(Player before, Player after, AgeSteps ageSteps, int resultsStep) {

    public PlayerEvolution {
        Objects.requireNonNull(before, "evolution player before must not be null");
        Objects.requireNonNull(after, "evolution player after must not be null");
        Objects.requireNonNull(ageSteps, "evolution age steps must not be null");
    }
}
