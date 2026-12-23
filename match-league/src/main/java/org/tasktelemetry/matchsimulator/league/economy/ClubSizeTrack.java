package org.tasktelemetry.matchsimulator.league.economy;

public record ClubSizeTrack(int seasonsFarBelowExpectations, int seasonsLargeInLowestSeries) {

    public ClubSizeTrack {
        requireNotNegative("seasonsFarBelowExpectations", seasonsFarBelowExpectations);
        requireNotNegative("seasonsLargeInLowestSeries", seasonsLargeInLowestSeries);
    }

    public static ClubSizeTrack none() {
        return new ClubSizeTrack(0, 0);
    }

    private static void requireNotNegative(String counterName, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(counterName + " must not be negative, found " + value);
        }
    }
}
