package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;
import java.util.Objects;

public record TermProfile(
        int youngestAgeForOneYear,
        int matureAge,
        double strongLevelFraction,
        List<Integer> initialShiftWeights,
        int initialSalaryVariationPercent) {

    private static final int WEIGHTS_TOTAL = 100;
    private static final int PERCENT_LIMIT = 99;

    public TermProfile {
        Objects.requireNonNull(initialShiftWeights, "initial shift weights must not be null");
        ProfileValueUtility.requirePositive("youngest age for one year", youngestAgeForOneYear);
        requireMatureAgeAfterYoung(youngestAgeForOneYear, matureAge);
        requireFractionInUnitRange(strongLevelFraction);
        initialShiftWeights = ProfileValueUtility.positiveListCopy("initial shift weights", initialShiftWeights);
        requireWeightsTotal(initialShiftWeights);
        ProfileValueUtility.requirePositive("initial salary variation percent", initialSalaryVariationPercent);
        ProfileValueUtility.requireAtMost("initial salary variation percent", initialSalaryVariationPercent,
                PERCENT_LIMIT);
    }

    private static void requireMatureAgeAfterYoung(int youngestAgeForOneYear, int matureAge) {
        if (matureAge <= youngestAgeForOneYear) {
            throw new IllegalArgumentException("mature age must be above " + youngestAgeForOneYear
                    + ", found " + matureAge);
        }
    }

    private static void requireFractionInUnitRange(double strongLevelFraction) {
        boolean inRange = strongLevelFraction > 0 && strongLevelFraction <= 1;
        if (!inRange) {
            throw new IllegalArgumentException("strong level fraction must be above 0 and at most 1, found "
                    + strongLevelFraction);
        }
    }

    private static void requireWeightsTotal(List<Integer> weights) {
        int total = weights.stream()
                .mapToInt(Integer::intValue)
                .sum();
        if (total != WEIGHTS_TOTAL) {
            throw new IllegalArgumentException("initial shift weights must sum to " + WEIGHTS_TOTAL
                    + ", found " + total);
        }
    }
}
