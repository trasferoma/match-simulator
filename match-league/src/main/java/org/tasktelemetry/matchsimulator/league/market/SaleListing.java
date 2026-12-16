package org.tasktelemetry.matchsimulator.league.market;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public record SaleListing(PlayerId id, String sellerTeam, int percent, int listedRounds) {

    public static final int MINIMUM_PERCENT = 30;
    public static final int MAXIMUM_PERCENT = 100;
    public static final int PERCENT_STEP = 10;

    public SaleListing {
        Objects.requireNonNull(id, "listing id must not be null");
        Objects.requireNonNull(sellerTeam, "listing seller team must not be null");
        requireAllowedPercent(percent);
        requireNotNegativeListedRounds(listedRounds);
    }

    public static boolean isAllowedPercent(int percent) {
        boolean withinBounds = percent >= MINIMUM_PERCENT && percent <= MAXIMUM_PERCENT;
        boolean onStep = percent % PERCENT_STEP == 0;
        return withinBounds && onStep;
    }

    public SaleListing withListedRounds(int newListedRounds) {
        return new SaleListing(id, sellerTeam, percent, newListedRounds);
    }

    private static void requireAllowedPercent(int percent) {
        if (!isAllowedPercent(percent)) {
            throw new IllegalArgumentException("listing percent must be between " + MINIMUM_PERCENT + " and "
                    + MAXIMUM_PERCENT + " in steps of " + PERCENT_STEP + ", found " + percent);
        }
    }

    private static void requireNotNegativeListedRounds(int listedRounds) {
        if (listedRounds < 0) {
            throw new IllegalArgumentException("listed rounds must not be negative, found " + listedRounds);
        }
    }
}
