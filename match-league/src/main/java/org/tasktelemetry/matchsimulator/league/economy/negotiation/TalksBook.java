package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public final class TalksBook {

    public static final TalksBook EMPTY = withoutEntries();

    private final SortedMap<PlayerId, RenewalTalks> talks;

    private TalksBook(SortedMap<PlayerId, RenewalTalks> talks) {
        this.talks = Collections.unmodifiableSortedMap(talks);
    }

    private static TalksBook withoutEntries() {
        SortedMap<PlayerId, RenewalTalks> noEntries = new TreeMap<>();
        return new TalksBook(noEntries);
    }

    public static TalksBook of(Map<PlayerId, RenewalTalks> entries) {
        Objects.requireNonNull(entries, "talks entries must not be null");
        SortedMap<PlayerId, RenewalTalks> sorted = new TreeMap<>();
        for (Map.Entry<PlayerId, RenewalTalks> entry : entries.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "talks entries must not contain a null key");
            Objects.requireNonNull(entry.getValue(), "talks entries must not contain a null value");
            sorted.put(entry.getKey(), entry.getValue());
        }
        return new TalksBook(sorted);
    }

    public Optional<RenewalTalks> talksOf(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        RenewalTalks found = talks.get(id);
        return Optional.ofNullable(found);
    }

    public TalksBook with(PlayerId id, RenewalTalks newTalks) {
        Objects.requireNonNull(id, "player id must not be null");
        Objects.requireNonNull(newTalks, "renewal talks must not be null");
        SortedMap<PlayerId, RenewalTalks> updated = new TreeMap<>(talks);
        updated.put(id, newTalks);
        return new TalksBook(updated);
    }

    public TalksBook without(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        SortedMap<PlayerId, RenewalTalks> updated = new TreeMap<>(talks);
        updated.remove(id);
        return new TalksBook(updated);
    }

    public SortedMap<PlayerId, RenewalTalks> entries() {
        return talks;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof TalksBook book && talks.equals(book.talks);
    }

    @Override
    public int hashCode() {
        return talks.hashCode();
    }

    @Override
    public String toString() {
        return "TalksBook" + talks;
    }
}
