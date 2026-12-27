package org.tasktelemetry.matchsimulator.league.records;

public enum RecordDirection {
    HIGHER,
    LOWER;

    public boolean isStrictlyBetter(int candidate, int current) {
        return switch (this) {
            case HIGHER -> candidate > current;
            case LOWER -> candidate < current;
        };
    }
}
