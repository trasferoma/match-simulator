package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public record PromotionFigures(ClubGroup group, List<ClubMarketRow> promoted) {

    private static final String LINE = "  %s: %d promosse, %d retrocesse subito (%.1f%%), posizione media nella"
            + " stagione dopo la promozione %.1f%n";
    private static final double PERCENT = 100.0;

    public PromotionFigures {
        Objects.requireNonNull(group, "group must not be null");
        Objects.requireNonNull(promoted, "promoted rows must not be null");
        promoted = List.copyOf(promoted);
    }

    public int promotedCount() {
        return promoted.size();
    }

    public long relegatedCount() {
        return promoted.stream()
                .filter(ClubMarketRow::isRelegatedAfterPromotion)
                .count();
    }

    public double relegatedShare() {
        return (double) relegatedCount() / promotedCount();
    }

    public double meanPosition() {
        return promoted.stream()
                .mapToInt(ClubMarketRow::finalPosition)
                .average()
                .orElse(0);
    }

    public String render() {
        String label = group.label();
        double relegatedPercent = relegatedShare() * PERCENT;
        int promotedTotal = promotedCount();
        long relegated = relegatedCount();
        double position = meanPosition();
        return String.format(Locale.ROOT, LINE, label, promotedTotal, relegated, relegatedPercent, position);
    }
}
