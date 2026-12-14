package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Locale;
import java.util.Objects;

public record ThresholdOutcome(GroupFigures measured, EconomyThresholds thresholds) {

    private static final String LINE = "%s%s: %d club, in rosso %d (%.1f%%, al massimo %d%%), monte stipendi sulle"
            + " entrate %.1f%% (fra %d%% e %d%%): %s%n";
    private static final String WITHIN = "entro la soglia";
    private static final String TOO_MANY_RED = "troppi club in rosso";
    private static final String PAYROLL_OUT = "monte stipendi fuori fascia";
    private static final String BOTH_PROBLEMS = TOO_MANY_RED + " e " + PAYROLL_OUT;
    private static final String WARNING_PREFIX = "AVVISO soglia non rispettata - ";
    private static final String NO_PREFIX = "";
    private static final double PERCENT = 100.0;

    public ThresholdOutcome {
        Objects.requireNonNull(measured, "measured group must not be null");
        Objects.requireNonNull(thresholds, "thresholds must not be null");
    }

    public boolean isRedWithinTheLimit() {
        double redPercent = measured.redShare() * PERCENT;
        return redPercent <= thresholds.maxRedClubPercent();
    }

    public boolean isPayrollWithinTheBand() {
        double payrollPercent = measured.payrollShare() * PERCENT;
        boolean atLeastMinimum = payrollPercent >= thresholds.minPayrollPercent();
        boolean atMostMaximum = payrollPercent <= thresholds.maxPayrollPercent();
        return atLeastMinimum && atMostMaximum;
    }

    public boolean isWithin() {
        return isRedWithinTheLimit() && isPayrollWithinTheBand();
    }

    public String render() {
        String prefix = isWithin() ? NO_PREFIX : WARNING_PREFIX;
        double redPercent = measured.redShare() * PERCENT;
        double payrollPercent = measured.payrollShare() * PERCENT;
        String label = measured.group().label();
        long redCount = measured.redCount();
        String verdict = verdict();
        return String.format(Locale.ROOT, LINE, prefix, label, measured.clubSeasons(), redCount, redPercent,
                thresholds.maxRedClubPercent(), payrollPercent, thresholds.minPayrollPercent(),
                thresholds.maxPayrollPercent(), verdict);
    }

    private String verdict() {
        if (isWithin()) {
            return WITHIN;
        }
        if (!isRedWithinTheLimit() && !isPayrollWithinTheBand()) {
            return BOTH_PROBLEMS;
        }
        return isRedWithinTheLimit() ? PAYROLL_OUT : TOO_MANY_RED;
    }
}
