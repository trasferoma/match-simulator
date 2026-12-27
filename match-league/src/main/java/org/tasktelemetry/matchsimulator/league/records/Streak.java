package org.tasktelemetry.matchsimulator.league.records;

public record Streak(int length, int firstMatch) {

    private static final int SINGLE_MATCH = 1;

    public Streak {
        if (length < SINGLE_MATCH || firstMatch < SINGLE_MATCH) {
            throw new IllegalArgumentException("streak length and first match must be at least " + SINGLE_MATCH
                    + ", were " + length + " and " + firstMatch);
        }
    }

    public static Streak startingAt(int match) {
        return new Streak(SINGLE_MATCH, match);
    }

    public Streak extended() {
        return new Streak(length + 1, firstMatch);
    }
}
