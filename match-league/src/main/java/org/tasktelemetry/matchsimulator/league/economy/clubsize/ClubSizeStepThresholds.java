package org.tasktelemetry.matchsimulator.league.economy.clubsize;

public record ClubSizeStepThresholds(int growthPositions, int descentPositions) {

    public ClubSizeStepThresholds {
        requireAtLeastOne("growth positions", growthPositions);
        requireAtLeastOne("descent positions", descentPositions);
    }

    private static void requireAtLeastOne(String name, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, found " + value);
        }
    }
}
