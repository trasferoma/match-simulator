package org.tasktelemetry.matchsimulator.league.market.lot;

import java.util.Objects;
import java.util.OptionalInt;

public final class MarketLotSchedule {

    private final int roundsBetweenLots;
    private final int playersPerSeries;

    private MarketLotSchedule(int roundsBetweenLots, int playersPerSeries) {
        this.roundsBetweenLots = roundsBetweenLots;
        this.playersPerSeries = playersPerSeries;
    }

    public static MarketLotSchedule of(MarketLotProfile profile) {
        Objects.requireNonNull(profile, "market lot profile must not be null");
        return new MarketLotSchedule(profile.roundsBetweenLots(), profile.playersPerSeries());
    }

    public OptionalInt lotNumberAfter(int closedRounds, int roundCount) {
        requireValidRounds(closedRounds, roundCount);
        if (!hasLotAfter(closedRounds, roundCount)) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(closedRounds / roundsBetweenLots);
    }

    public int playersPerSeries() {
        return playersPerSeries;
    }

    private boolean hasLotAfter(int closedRounds, int roundCount) {
        boolean lotsEnabled = playersPerSeries > 0;
        boolean onLotBoundary = closedRounds >= 1 && closedRounds % roundsBetweenLots == 0;
        boolean roomForNextLot = closedRounds + roundsBetweenLots <= roundCount;
        return lotsEnabled && onLotBoundary && roomForNextLot;
    }

    private static void requireValidRounds(int closedRounds, int roundCount) {
        if (roundCount < 1) {
            throw new IllegalArgumentException("round count must be positive, found " + roundCount);
        }
        if (closedRounds < 0 || closedRounds > roundCount) {
            throw new IllegalArgumentException(
                    "closed rounds must be between 0 and " + roundCount + ", found " + closedRounds);
        }
    }
}
