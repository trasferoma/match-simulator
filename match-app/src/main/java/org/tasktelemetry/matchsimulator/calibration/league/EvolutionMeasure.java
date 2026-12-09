package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Locale;

public record EvolutionMeasure(
        int seasonNumber,
        double meanAge,
        int retired,
        int arrived,
        double valueDeviation,
        double fiveStarShare,
        double clippedShare) {

    private static final double PERCENT = 100.0;
    private static final String LINE = "  evoluzione della stagione %2d: eta media %.2f | ritirati %d, nuovi %d"
            + " | dispersione dei valori %.2f | 5 stelle %.1f%% | attributi a 1 o 100 %.2f%%%n";

    public EvolutionMeasure {
        requireNotNegative("retired", retired);
        requireNotNegative("arrived", arrived);
        requireShare("five star share", fiveStarShare);
        requireShare("clipped share", clippedShare);
    }

    public String render() {
        double fiveStarPercent = fiveStarShare * PERCENT;
        double clippedPercent = clippedShare * PERCENT;
        return String.format(Locale.ROOT, LINE, seasonNumber, meanAge, retired, arrived, valueDeviation,
                fiveStarPercent, clippedPercent);
    }

    private static void requireNotNegative(String field, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(field + " must not be negative, was " + value);
        }
    }

    private static void requireShare(String field, double value) {
        if (value < 0.0 || value > 1.0) {
            throw new IllegalArgumentException(field + " must be between 0 and 1, was " + value);
        }
    }
}
