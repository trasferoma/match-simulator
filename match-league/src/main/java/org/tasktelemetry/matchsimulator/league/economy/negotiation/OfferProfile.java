package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.List;
import java.util.Objects;

public record OfferProfile(
        int offensiveBelowPercent,
        int offensiveCost,
        int normalCost,
        int closeFromPercent,
        int closeGapClosedPercent,
        int nearFromPercent,
        int nearGapClosedPercent,
        List<Integer> offerStepsPercent) {

    private static final int FULL_PERCENT = 100;

    public OfferProfile {
        Objects.requireNonNull(offerStepsPercent, "offer steps percent must not be null");
        NegotiationValueUtility.requirePositive("offensive below percent", offensiveBelowPercent);
        NegotiationValueUtility.requirePositive("normal cost", normalCost);
        requireOffensiveCostNotBelowNormal(offensiveCost, normalCost);
        requireThresholdsInOrder(offensiveBelowPercent, nearFromPercent, closeFromPercent);
        NegotiationValueUtility.requirePositive("near gap closed percent", nearGapClosedPercent);
        requireCloseClosesAtLeastNear(closeGapClosedPercent, nearGapClosedPercent);
        offerStepsPercent = List.copyOf(offerStepsPercent);
        requireStepsFromFullRequestDownwards(offerStepsPercent);
    }

    private static void requireOffensiveCostNotBelowNormal(int offensiveCost, int normalCost) {
        if (offensiveCost < normalCost) {
            throw new IllegalArgumentException("offensive cost must be at least the normal cost " + normalCost
                    + ", found " + offensiveCost);
        }
    }

    private static void requireThresholdsInOrder(int offensiveBelowPercent, int nearFromPercent,
            int closeFromPercent) {
        boolean inOrder = offensiveBelowPercent < nearFromPercent
                && nearFromPercent < closeFromPercent
                && closeFromPercent <= FULL_PERCENT;
        if (!inOrder) {
            throw new IllegalArgumentException("offer thresholds must satisfy offensive below " + offensiveBelowPercent
                    + " < near from " + nearFromPercent + " < close from " + closeFromPercent + " <= "
                    + FULL_PERCENT);
        }
    }

    private static void requireCloseClosesAtLeastNear(int closeGapClosedPercent, int nearGapClosedPercent) {
        boolean ordered = closeGapClosedPercent >= nearGapClosedPercent && closeGapClosedPercent <= FULL_PERCENT;
        if (!ordered) {
            throw new IllegalArgumentException("close gap closed percent must be between the near one "
                    + nearGapClosedPercent + " and " + FULL_PERCENT + ", found " + closeGapClosedPercent);
        }
    }

    private static void requireStepsFromFullRequestDownwards(List<Integer> steps) {
        if (steps.isEmpty() || steps.get(0) != FULL_PERCENT) {
            throw new IllegalArgumentException("offer steps percent must start at " + FULL_PERCENT
                    + ", found " + steps);
        }
        for (int index = 1; index < steps.size(); index++) {
            int previous = steps.get(index - 1);
            int step = steps.get(index);
            requireStepBelowPrevious(previous, step);
        }
    }

    private static void requireStepBelowPrevious(int previous, int step) {
        boolean descending = step > 0 && step < previous;
        if (!descending) {
            throw new IllegalArgumentException("offer steps percent must be positive and strictly decreasing, found "
                    + step + " after " + previous);
        }
    }
}
