package org.tasktelemetry.matchsimulator.league.management;

public record FinancesImpactProfile(
        int everyRounds,
        int lowThresholdPercentOfPayroll,
        int lowTenths,
        int negativeTenths) {

    private static final int PERCENT = 100;

    public FinancesImpactProfile {
        requirePositive("rounds between finances reviews", everyRounds);
        requirePositive("low balance threshold percent of payroll", lowThresholdPercentOfPayroll);
        requireNegative("low finances impact", lowTenths);
        requireNegative("negative finances impact", negativeTenths);
        requireNegativeNotMilderThanLow(lowTenths, negativeTenths);
    }

    public boolean isReviewRound(int closedRounds) {
        boolean anyRoundClosed = closedRounds > 0;
        boolean onTheRhythm = closedRounds % everyRounds == 0;
        return anyRoundClosed && onTheRhythm;
    }

    public int lowThresholdThousandsOf(int payrollThousands) {
        long scaledPayroll = (long) payrollThousands * lowThresholdPercentOfPayroll;
        return (int) (scaledPayroll / PERCENT);
    }

    private static void requirePositive(String name, int value) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive, found " + value);
        }
    }

    private static void requireNegative(String name, int value) {
        if (value >= 0) {
            throw new IllegalArgumentException(name + " must be negative, found " + value);
        }
    }

    private static void requireNegativeNotMilderThanLow(int lowTenths, int negativeTenths) {
        if (negativeTenths > lowTenths) {
            throw new IllegalArgumentException("negative finances impact must not be milder than the low one, found "
                    + negativeTenths + " after " + lowTenths);
        }
    }
}
