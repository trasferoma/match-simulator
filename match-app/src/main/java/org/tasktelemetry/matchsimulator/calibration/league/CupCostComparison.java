package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Locale;

public record CupCostComparison(double withoutCupMillis, double withCupMillis, int repetitions) {

    private static final String LINE = "Stagione senza coppa: %9.0f ms; con coppa: %9.0f ms; rapporto: %.3f"
            + " (media di %d misure)%n";

    public double ratio() {
        return withCupMillis / withoutCupMillis;
    }

    public String render() {
        double ratio = ratio();
        return String.format(Locale.ROOT, LINE, withoutCupMillis, withCupMillis, ratio, repetitions);
    }
}
