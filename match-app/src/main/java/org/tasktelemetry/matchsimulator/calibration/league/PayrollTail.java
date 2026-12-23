package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Predicate;

public record PayrollTail(List<ClubSeasonFigures> rows, int highPayrollPercent) {

    private static final String TAIL = "  coda dei stipendi: oltre il %d%% delle entrate %.1f%% dei club-stagioni;"
            + " stipendi sulle entrate: 90° percentile %.1f%%, massimo %.1f%%;"
            + " stipendi oltre la sola quota della serie %.1f%%;"
            + " saldo a inizio stagione sotto un decimo degli stipendi %.1f%%%n";
    private static final double PERCENT = 100.0;
    private static final long PERCENT_BASE = 100L;
    private static final double PERCENTILE = 0.9;
    private static final int OPENING_FRACTION = 10;

    public PayrollTail {
        Objects.requireNonNull(rows, "rows must not be null");
        rows = List.copyOf(rows);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("rows must not be empty");
        }
    }

    public double highPayrollShare() {
        return shareOf(this::hasHighPayroll);
    }

    public double aboveSeriesIncomeShare() {
        return shareOf(row -> row.payrollThousands() > row.seriesIncomeThousands());
    }

    public double thinOpeningShare() {
        return shareOf(row -> row.openingBalanceThousands() * OPENING_FRACTION < row.payrollThousands());
    }

    public double maxPayrollRatio() {
        return rows.stream()
                .mapToDouble(this::payrollRatioOf)
                .max()
                .orElseThrow();
    }

    public double ninetiethPercentilePayrollRatio() {
        double[] sortedRatios = rows.stream()
                .mapToDouble(this::payrollRatioOf)
                .sorted()
                .toArray();
        int nearestRank = (int) Math.ceil(PERCENTILE * sortedRatios.length);
        return sortedRatios[nearestRank - 1];
    }

    public String render() {
        double highPercent = highPayrollShare() * PERCENT;
        double percentile = ninetiethPercentilePayrollRatio() * PERCENT;
        double maxPercent = maxPayrollRatio() * PERCENT;
        double aboveSeriesPercent = aboveSeriesIncomeShare() * PERCENT;
        double thinOpeningPercent = thinOpeningShare() * PERCENT;
        return String.format(Locale.ROOT, TAIL, highPayrollPercent, highPercent, percentile, maxPercent,
                aboveSeriesPercent, thinOpeningPercent);
    }

    private boolean hasHighPayroll(ClubSeasonFigures row) {
        long payrollScaled = (long) row.payrollThousands() * PERCENT_BASE;
        long limitScaled = (long) row.incomeThousands() * highPayrollPercent;
        return payrollScaled > limitScaled;
    }

    private double payrollRatioOf(ClubSeasonFigures row) {
        return (double) row.payrollThousands() / row.incomeThousands();
    }

    private double shareOf(Predicate<ClubSeasonFigures> condition) {
        long matching = rows.stream()
                .filter(condition)
                .count();
        return (double) matching / rows.size();
    }
}
