package org.tasktelemetry.matchsimulator.league.records;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

public final class RecordBook {

    private final SortedMap<RecordKey, RecordMark> marks;

    private RecordBook(SortedMap<RecordKey, RecordMark> marks) {
        this.marks = Collections.unmodifiableSortedMap(marks);
    }

    public static RecordBook empty() {
        SortedMap<RecordKey, RecordMark> nothing = new TreeMap<>();
        return new RecordBook(nothing);
    }

    public static RecordBook of(Map<RecordKey, RecordMark> entries) {
        Objects.requireNonNull(entries, "record book entries must not be null");
        SortedMap<RecordKey, RecordMark> copy = new TreeMap<>();
        copy.putAll(entries);
        copy.values().forEach(Objects::requireNonNull);
        return new RecordBook(copy);
    }

    public Optional<RecordMark> markOf(RecordKey key) {
        Objects.requireNonNull(key, "record key must not be null");
        RecordMark mark = marks.get(key);
        return Optional.ofNullable(mark);
    }

    public SortedMap<RecordKey, RecordMark> entries() {
        return marks;
    }

    public RecordBookUpdate with(List<RecordCandidate> candidates) {
        Objects.requireNonNull(candidates, "record candidates must not be null");
        SortedMap<RecordKey, RecordMark> bestCandidates = bestByKey(candidates);
        SortedMap<RecordKey, RecordMark> improvements = improvementsAmong(bestCandidates);
        RecordBook updatedBook = rewrittenWith(improvements);
        List<BrokenRecord> broken = brokenBy(improvements);
        return new RecordBookUpdate(updatedBook, broken);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof RecordBook book && marks.equals(book.marks);
    }

    @Override
    public int hashCode() {
        return marks.hashCode();
    }

    @Override
    public String toString() {
        return "RecordBook" + marks;
    }

    private SortedMap<RecordKey, RecordMark> bestByKey(List<RecordCandidate> candidates) {
        SortedMap<RecordKey, RecordMark> best = new TreeMap<>();
        for (RecordCandidate candidate : candidates) {
            RecordKey key = candidate.key();
            RecordMark mark = candidate.mark();
            best.merge(key, mark, (kept, next) -> preferred(key, kept, next));
        }
        return best;
    }

    private RecordMark preferred(RecordKey key, RecordMark kept, RecordMark next) {
        return isBetter(key, next, kept) ? next : kept;
    }

    private SortedMap<RecordKey, RecordMark> improvementsAmong(SortedMap<RecordKey, RecordMark> candidates) {
        SortedMap<RecordKey, RecordMark> improvements = new TreeMap<>(candidates);
        improvements.entrySet().removeIf(this::doesNotImprove);
        return improvements;
    }

    private boolean doesNotImprove(Map.Entry<RecordKey, RecordMark> candidate) {
        RecordKey key = candidate.getKey();
        RecordMark written = marks.get(key);
        return written != null && !isBetter(key, candidate.getValue(), written);
    }

    private RecordBook rewrittenWith(SortedMap<RecordKey, RecordMark> improvements) {
        SortedMap<RecordKey, RecordMark> updated = new TreeMap<>(marks);
        updated.putAll(improvements);
        return new RecordBook(updated);
    }

    private List<BrokenRecord> brokenBy(SortedMap<RecordKey, RecordMark> improvements) {
        return improvements.entrySet().stream()
                .filter(this::isAnnounced)
                .map(this::toBrokenRecord)
                .toList();
    }

    private boolean isAnnounced(Map.Entry<RecordKey, RecordMark> improvement) {
        RecordMark previous = marks.get(improvement.getKey());
        return previous != null && !improvement.getValue().continuesRunOf(previous);
    }

    private BrokenRecord toBrokenRecord(Map.Entry<RecordKey, RecordMark> improvement) {
        RecordKey key = improvement.getKey();
        RecordMark previous = marks.get(key);
        return new BrokenRecord(key, previous, improvement.getValue());
    }

    private boolean isBetter(RecordKey key, RecordMark candidate, RecordMark current) {
        RecordDirection direction = key.kind().direction();
        return direction.isStrictlyBetter(candidate.value(), current.value());
    }
}
