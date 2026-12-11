package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;

public record ApprovalScaleProfile(
        int openingTenths,
        int minimumTenths,
        int maximumTenths,
        int maxDropPerClosingTenths,
        List<Integer> bandLowerBoundsTenths,
        int recentChangesKept,
        int confirmationFloorTenths) {

    public ApprovalScaleProfile {
        Objects.requireNonNull(bandLowerBoundsTenths, "band lower bounds must not be null");
        bandLowerBoundsTenths = List.copyOf(bandLowerBoundsTenths);
        requireNonNegativeMinimum(minimumTenths);
        requireOneBoundPerBandAfterTheFirst(bandLowerBoundsTenths);
        requireAscendingBounds(bandLowerBoundsTenths);
        requireBoundsWithinScale(bandLowerBoundsTenths, minimumTenths, maximumTenths);
        requireOpeningWithinScale(openingTenths, minimumTenths, maximumTenths);
        requirePositiveMaxDrop(maxDropPerClosingTenths);
        requireAtLeastOneRecentChangeKept(recentChangesKept);
        requireConfirmationFloorWithinScale(confirmationFloorTenths, minimumTenths, maximumTenths);
    }

    private static void requireNonNegativeMinimum(int minimumTenths) {
        if (minimumTenths < 0) {
            throw new IllegalArgumentException("minimum approval must not be negative, found " + minimumTenths);
        }
    }

    private static void requireOneBoundPerBandAfterTheFirst(List<Integer> bounds) {
        int expected = ApprovalBand.values().length - 1;
        if (bounds.size() != expected) {
            throw new IllegalArgumentException("band lower bounds must be " + expected
                    + ", one fewer than the bands, found " + bounds.size());
        }
    }

    private static void requireAscendingBounds(List<Integer> bounds) {
        for (int index = 1; index < bounds.size(); index++) {
            if (bounds.get(index) <= bounds.get(index - 1)) {
                throw new IllegalArgumentException("band lower bounds must be strictly ascending, found " + bounds);
            }
        }
    }

    private static void requireBoundsWithinScale(List<Integer> bounds, int minimumTenths, int maximumTenths) {
        int lowest = bounds.get(0);
        int lastIndex = bounds.size() - 1;
        int highest = bounds.get(lastIndex);
        if (lowest <= minimumTenths || highest > maximumTenths) {
            throw new IllegalArgumentException("band lower bounds must be above the minimum and within the maximum,"
                    + " found " + bounds);
        }
    }

    private static void requireOpeningWithinScale(int openingTenths, int minimumTenths, int maximumTenths) {
        if (openingTenths < minimumTenths || openingTenths > maximumTenths) {
            throw new IllegalArgumentException("opening approval must be within the scale, found " + openingTenths);
        }
    }

    private static void requirePositiveMaxDrop(int maxDropPerClosingTenths) {
        if (maxDropPerClosingTenths <= 0) {
            throw new IllegalArgumentException("max drop per closing must be positive, found "
                    + maxDropPerClosingTenths);
        }
    }

    private static void requireAtLeastOneRecentChangeKept(int recentChangesKept) {
        if (recentChangesKept < 1) {
            throw new IllegalArgumentException("recent changes kept must be at least 1, found " + recentChangesKept);
        }
    }

    private static void requireConfirmationFloorWithinScale(
            int confirmationFloorTenths, int minimumTenths, int maximumTenths) {
        if (confirmationFloorTenths < minimumTenths || confirmationFloorTenths > maximumTenths) {
            throw new IllegalArgumentException("confirmation floor must be within the scale, found "
                    + confirmationFloorTenths);
        }
    }
}
