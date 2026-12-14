package org.tasktelemetry.matchsimulator.calibration.league;

public record EconomyThresholds(int maxRedClubPercent, int minPayrollPercent, int maxPayrollPercent,
        int minCheaperReplacementPercent) {

    private static final int MAX_PERCENT = 100;

    public EconomyThresholds {
        requirePercent("max red club percent", maxRedClubPercent);
        requirePercent("min payroll percent", minPayrollPercent);
        requirePercent("max payroll percent", maxPayrollPercent);
        requirePercent("min cheaper replacement percent", minCheaperReplacementPercent);
        requirePayrollBandNotEmpty(minPayrollPercent, maxPayrollPercent);
    }

    public static EconomyThresholds defaults() {
        int maxRedClubPercent = 10;
        int minPayrollPercent = 55;
        int maxPayrollPercent = 75;
        int minCheaperReplacementPercent = 80;
        return new EconomyThresholds(maxRedClubPercent, minPayrollPercent, maxPayrollPercent,
                minCheaperReplacementPercent);
    }

    private static void requirePercent(String name, int percent) {
        if (percent < 0 || percent > MAX_PERCENT) {
            throw new IllegalArgumentException(name + " must be between 0 and " + MAX_PERCENT + ", was " + percent);
        }
    }

    private static void requirePayrollBandNotEmpty(int minPayrollPercent, int maxPayrollPercent) {
        if (minPayrollPercent >= maxPayrollPercent) {
            throw new IllegalArgumentException("min payroll percent " + minPayrollPercent
                    + " must be below max payroll percent " + maxPayrollPercent);
        }
    }
}
