package org.tasktelemetry.matchsimulator.league.model;

public record PlayerId(int value) implements Comparable<PlayerId> {

    public PlayerId {
        if (value < 1) {
            throw new IllegalArgumentException("player id must be positive, was " + value);
        }
    }

    public static PlayerId of(int value) {
        return new PlayerId(value);
    }

    @Override
    public int compareTo(PlayerId other) {
        return Integer.compare(value, other.value);
    }
}
