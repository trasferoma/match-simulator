package org.tasktelemetry.matchsimulator.league.records;

import java.util.Comparator;
import java.util.Objects;

public record RecordKey(RecordKind kind, String division) implements Comparable<RecordKey> {

    private static final String NO_DIVISION = "";
    private static final Comparator<RecordKey> BY_KIND_THEN_DIVISION =
            Comparator.comparing(RecordKey::kind).thenComparing(RecordKey::division);

    public RecordKey {
        Objects.requireNonNull(kind, "record kind must not be null");
        Objects.requireNonNull(division, "record division must not be null");
        requireDivisionMatchingTheKind(kind, division);
    }

    public static RecordKey of(RecordKind kind) {
        return new RecordKey(kind, NO_DIVISION);
    }

    @Override
    public int compareTo(RecordKey other) {
        return BY_KIND_THEN_DIVISION.compare(this, other);
    }

    private static void requireDivisionMatchingTheKind(RecordKind kind, String division) {
        boolean matching = kind.separatedByDivision() ? !division.isBlank() : division.equals(NO_DIVISION);
        if (!matching) {
            throw new IllegalArgumentException("a division is required only by the kinds separated by division, was '"
                    + division + "' for " + kind);
        }
    }
}
