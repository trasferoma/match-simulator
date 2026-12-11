package org.tasktelemetry.matchsimulator.league.presentation;

import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolution;

record EvolutionDelta(
        PlayerEvolution evolution, int starsBefore, int starsAfter, int averageBefore, int averageAfter) {

    StarsTrend starsTrend() {
        if (starsAfter > starsBefore) {
            return StarsTrend.GAINED;
        }
        if (starsAfter < starsBefore) {
            return StarsTrend.LOST;
        }
        return StarsTrend.STEADY;
    }

    int starsMagnitude() {
        return Math.abs(starsAfter - starsBefore);
    }

    int averageMagnitude() {
        return Math.abs(averageDifference());
    }

    int averageDifference() {
        return averageAfter - averageBefore;
    }

    boolean hasSteadyStars() {
        return starsTrend() == StarsTrend.STEADY;
    }

    boolean hasChangedAverage() {
        return averageDifference() != 0;
    }

    boolean isUnchanged() {
        return hasSteadyStars() && !hasChangedAverage();
    }
}
