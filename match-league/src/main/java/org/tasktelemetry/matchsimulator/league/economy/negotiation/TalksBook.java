package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class TalksBook {

    public static final TalksBook EMPTY = withoutEntries();

    private final SortedMap<PlayerKey, RenewalTalks> talks;

    private TalksBook(SortedMap<PlayerKey, RenewalTalks> talks) {
        this.talks = Collections.unmodifiableSortedMap(talks);
    }

    private static TalksBook withoutEntries() {
        SortedMap<PlayerKey, RenewalTalks> noEntries = new TreeMap<>();
        return new TalksBook(noEntries);
    }

    public static TalksBook of(Map<PlayerKey, RenewalTalks> entries) {
        Objects.requireNonNull(entries, "talks entries must not be null");
        SortedMap<PlayerKey, RenewalTalks> sorted = new TreeMap<>();
        for (Map.Entry<PlayerKey, RenewalTalks> entry : entries.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "talks entries must not contain a null key");
            Objects.requireNonNull(entry.getValue(), "talks entries must not contain a null value");
            sorted.put(entry.getKey(), entry.getValue());
        }
        return new TalksBook(sorted);
    }

    public Optional<RenewalTalks> talksOf(PlayerKey key) {
        Objects.requireNonNull(key, "player key must not be null");
        RenewalTalks found = talks.get(key);
        return Optional.ofNullable(found);
    }

    public TalksBook with(PlayerKey key, RenewalTalks newTalks) {
        Objects.requireNonNull(key, "player key must not be null");
        Objects.requireNonNull(newTalks, "renewal talks must not be null");
        SortedMap<PlayerKey, RenewalTalks> updated = new TreeMap<>(talks);
        updated.put(key, newTalks);
        return new TalksBook(updated);
    }

    public TalksBook without(PlayerKey key) {
        Objects.requireNonNull(key, "player key must not be null");
        SortedMap<PlayerKey, RenewalTalks> updated = new TreeMap<>(talks);
        updated.remove(key);
        return new TalksBook(updated);
    }

    public SortedMap<PlayerKey, RenewalTalks> entries() {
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
