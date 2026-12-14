package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.economy.ClubSize;

public record ClubGroup(int seriesRank, ClubSize size) implements Comparable<ClubGroup> {

    private static final Comparator<ClubGroup> ORDER = Comparator.comparingInt(ClubGroup::seriesRank)
            .thenComparing(ClubGroup::size);
    private static final String LABEL = "serie %d, club %s";

    public ClubGroup {
        Objects.requireNonNull(size, "club size must not be null");
        if (seriesRank < 1) {
            throw new IllegalArgumentException("series rank must be at least 1, was " + seriesRank);
        }
    }

    @Override
    public int compareTo(ClubGroup other) {
        return ORDER.compare(this, other);
    }

    public String label() {
        String sizeWord = sizeWord();
        return String.format(Locale.ROOT, LABEL, seriesRank, sizeWord);
    }

    private String sizeWord() {
        return switch (size) {
            case SMALL -> "piccolo";
            case MEDIUM -> "medio";
            case LARGE -> "grande";
        };
    }
}
