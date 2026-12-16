package org.tasktelemetry.matchsimulator.league.market;

import java.util.List;
import java.util.Objects;

public record PriceProfile(
        double priceMultiplier,
        int freeAgentPercent,
        int userMinimumPercent,
        int userMaximumPercent,
        int userStepPercent,
        int bargainBelowPercent,
        int minimumPriceThousands,
        List<Integer> priceBandUpperBoundsThousands) {

    private static final int MAXIMUM_PERCENT = 100;

    public PriceProfile {
        Objects.requireNonNull(priceBandUpperBoundsThousands, "price band upper bounds must not be null");
        requirePositive("price multiplier", priceMultiplier);
        requirePercent("free agent percent", freeAgentPercent);
        requirePercent("bargain below percent", bargainBelowPercent);
        requirePositive("minimum price", minimumPriceThousands);
        requireUserPercentsOfferable(userMinimumPercent, userMaximumPercent, userStepPercent);
        priceBandUpperBoundsThousands = increasingPositiveCopy(priceBandUpperBoundsThousands);
    }

    private static void requirePositive(String name, double value) {
        boolean usable = value > 0 && Double.isFinite(value);
        if (!usable) {
            throw new IllegalArgumentException(name + " must be positive, found " + value);
        }
    }

    private static void requirePercent(String name, int value) {
        if (value < 1 || value > MAXIMUM_PERCENT) {
            throw new IllegalArgumentException(name + " must be between 1 and " + MAXIMUM_PERCENT + ", found "
                    + value);
        }
    }

    private static void requireUserPercentsOfferable(int minimum, int maximum, int step) {
        if (step <= 0) {
            throw new IllegalArgumentException("user step percent must be positive, found " + step);
        }
        if (minimum > maximum) {
            throw new IllegalArgumentException("user minimum percent " + minimum
                    + " must not exceed the user maximum percent " + maximum);
        }
        if ((maximum - minimum) % step != 0) {
            throw new IllegalArgumentException("user percents from " + minimum + " to " + maximum
                    + " must be reachable in steps of " + step);
        }
        for (int percent = minimum; percent <= maximum; percent += step) {
            requireAllowedListingPercent(percent);
        }
    }

    private static void requireAllowedListingPercent(int percent) {
        if (!SaleListing.isAllowedPercent(percent)) {
            throw new IllegalArgumentException("user percent " + percent + " is not a percent a listing can carry");
        }
    }

    private static List<Integer> increasingPositiveCopy(List<Integer> bounds) {
        if (bounds.isEmpty()) {
            throw new IllegalArgumentException("price band upper bounds must not be empty");
        }
        int previous = 0;
        for (int bound : bounds) {
            if (bound <= previous) {
                throw new IllegalArgumentException("price band upper bounds must be positive and increasing, "
                        + bound + " follows " + previous);
            }
            previous = bound;
        }
        return List.copyOf(bounds);
    }
}
