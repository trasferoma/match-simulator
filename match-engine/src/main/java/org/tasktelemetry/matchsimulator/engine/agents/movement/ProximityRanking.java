package org.tasktelemetry.matchsimulator.engine.agents.movement;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;

public final class ProximityRanking {

    private final MatchRandom random;
    private final double tieTolerance;

    public ProximityRanking(MatchRandom random, double tieTolerance) {
        this.random = Objects.requireNonNull(random, "match random must not be null");
        this.tieTolerance = tieTolerance;
    }

    public Optional<PitchAgents.Agent> closest(PitchAgents agents, ToDoubleFunction<PitchAgents.Agent> cost) {
        List<PitchAgents.Agent> everyone = agents.all();
        return closest(everyone, cost);
    }

    public Optional<PitchAgents.Agent> closest(List<PitchAgents.Agent> candidates,
            ToDoubleFunction<PitchAgents.Agent> cost) {
        PitchAgents.Agent best = null;
        double lowest = Double.POSITIVE_INFINITY;
        int tied = 0;
        for (PitchAgents.Agent candidate : candidates) {
            double candidateCost = cost.applyAsDouble(candidate);
            if (candidateCost < lowest - tieTolerance) {
                best = candidate;
                lowest = candidateCost;
                tied = 1;
            } else if (candidateCost < Double.POSITIVE_INFINITY && candidateCost <= lowest + tieTolerance) {
                tied++;
                best = drawnBetween(best, candidate, tied);
            }
        }
        return Optional.ofNullable(best);
    }

    private PitchAgents.Agent drawnBetween(PitchAgents.Agent holder, PitchAgents.Agent candidate, int tied) {
        int draw = random.nextIntInclusive(1, tied);
        return draw == 1 ? candidate : holder;
    }
}
