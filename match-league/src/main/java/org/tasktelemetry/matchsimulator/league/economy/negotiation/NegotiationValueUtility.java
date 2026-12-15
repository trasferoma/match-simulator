package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;

final class NegotiationValueUtility {

    private NegotiationValueUtility() {
    }

    static void requirePositive(String name, int value) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive, found " + value);
        }
    }

    static void requireNotNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, found " + value);
        }
    }

    static void requireAtMost(String name, int value, int limit) {
        if (value > limit) {
            throw new IllegalArgumentException(name + " must be at most " + limit + ", found " + value);
        }
    }

    static void requireInRange(String name, int value, int minimum, int maximum) {
        boolean inRange = value >= minimum && value <= maximum;
        if (!inRange) {
            throw new IllegalArgumentException(name + " must be between " + minimum + " and " + maximum
                    + ", found " + value);
        }
    }

    static void requireContractYears(String name, int years) {
        requireInRange(name, years, PlayerContract.MIN_YEARS, PlayerContract.MAX_YEARS);
    }
}
