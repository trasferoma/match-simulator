package org.tasktelemetry.matchsimulator.league.management.message;

public record PositionUpsetProfile(int minGap, int minRounds) {

    private static final int DEFAULT_MIN_GAP = 10;
    private static final int DEFAULT_MIN_ROUNDS = 5;

    public PositionUpsetProfile {
        requireAtLeastOne("position upset minimum gap", minGap);
        requireAtLeastOne("position upset minimum rounds", minRounds);
    }

    public static PositionUpsetProfile defaults() {
        return new PositionUpsetProfile(DEFAULT_MIN_GAP, DEFAULT_MIN_ROUNDS);
    }

    private static void requireAtLeastOne(String name, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, found " + value);
        }
    }
}
