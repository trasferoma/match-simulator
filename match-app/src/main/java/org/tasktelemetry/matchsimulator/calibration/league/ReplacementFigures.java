package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

public record ReplacementFigures(String label, List<Replacement> samples) {

    private static final String LINE = "%s: %d sostituzioni, stipendio minore dell'uscito nel %.1f%% dei casi"
            + " (minimo %d%%); stipendio medio uscito %.0f mila, sostituto %.0f mila; livello medio uscito %.2f,"
            + " sostituto %.2f%n";
    private static final String WARNING_PREFIX = "AVVISO soglia non rispettata - ";
    private static final String NO_PREFIX = "";
    private static final double PERCENT = 100.0;

    public ReplacementFigures {
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(samples, "samples must not be null");
        samples = List.copyOf(samples);
    }

    public boolean isEmpty() {
        return samples.isEmpty();
    }

    public double cheaperShare() {
        long cheaper = samples.stream()
                .filter(Replacement::isCheaperThanTheLeaver)
                .count();
        return (double) cheaper / samples.size();
    }

    public boolean isWithin(EconomyThresholds thresholds) {
        double cheaperPercent = cheaperShare() * PERCENT;
        return cheaperPercent >= thresholds.minCheaperReplacementPercent();
    }

    public String render(EconomyThresholds thresholds, boolean withWarning) {
        String prefix = withWarning && !isWithin(thresholds) ? WARNING_PREFIX : NO_PREFIX;
        double cheaperPercent = cheaperShare() * PERCENT;
        double leaverSalary = meanOfInt(Replacement::leaverSalaryThousands);
        double replacementSalary = meanOfInt(Replacement::replacementSalaryThousands);
        double leaverLevel = meanOfDouble(Replacement::leaverLevel);
        double replacementLevel = meanOfDouble(Replacement::replacementLevel);
        String line = String.format(Locale.ROOT, LINE, label, samples.size(), cheaperPercent,
                thresholds.minCheaperReplacementPercent(), leaverSalary, replacementSalary, leaverLevel,
                replacementLevel);
        return prefix + line;
    }

    private double meanOfInt(ToIntFunction<Replacement> value) {
        return samples.stream()
                .mapToInt(value)
                .average()
                .orElseThrow();
    }

    private double meanOfDouble(ToDoubleFunction<Replacement> value) {
        return samples.stream()
                .mapToDouble(value)
                .average()
                .orElseThrow();
    }
}
