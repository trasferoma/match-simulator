package org.tasktelemetry.matchsimulator.league.market.lot;

public record MarketLotProfile(int roundsBetweenLots, int playersPerSeries) {

    private static final int DEFAULT_ROUNDS_BETWEEN_LOTS = 6;
    private static final int DEFAULT_PLAYERS_PER_SERIES = 5;

    public MarketLotProfile {
        requirePositive("rounds between lots", roundsBetweenLots);
        requireNotNegative("players per series", playersPerSeries);
    }

    public static MarketLotProfile defaults() {
        return new MarketLotProfile(DEFAULT_ROUNDS_BETWEEN_LOTS, DEFAULT_PLAYERS_PER_SERIES);
    }

    private static void requirePositive(String name, int value) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive, found " + value);
        }
    }

    private static void requireNotNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, found " + value);
        }
    }
}
