package org.tasktelemetry.matchsimulator.league.tally;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public final class TallyLedger {

    public static final TallyLedger EMPTY = withoutEntries();

    private final SortedMap<PlayerId, SeasonTally> tallies;

    private TallyLedger(SortedMap<PlayerId, SeasonTally> tallies) {
        this.tallies = Collections.unmodifiableSortedMap(tallies);
    }

    private static TallyLedger withoutEntries() {
        SortedMap<PlayerId, SeasonTally> noEntries = new TreeMap<>();
        return new TallyLedger(noEntries);
    }

    public static TallyLedger of(Map<PlayerId, SeasonTally> entries) {
        Objects.requireNonNull(entries, "ledger entries must not be null");
        SortedMap<PlayerId, SeasonTally> sorted = new TreeMap<>();
        for (Map.Entry<PlayerId, SeasonTally> entry : entries.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "ledger entries must not contain a null key");
            Objects.requireNonNull(entry.getValue(), "ledger entries must not contain a null value");
            sorted.put(entry.getKey(), entry.getValue());
        }
        return new TallyLedger(sorted);
    }

    public TallyLedger withTally(PlayerId id, SeasonTally tally) {
        Objects.requireNonNull(id, "player id must not be null");
        Objects.requireNonNull(tally, "tally must not be null");
        Map<PlayerId, SeasonTally> single = Collections.singletonMap(id, tally);
        return withTallies(single);
    }

    public TallyLedger withTallies(Map<PlayerId, SeasonTally> additions) {
        Objects.requireNonNull(additions, "tallies must not be null");
        SortedMap<PlayerId, SeasonTally> updated = new TreeMap<>(tallies);
        for (Map.Entry<PlayerId, SeasonTally> addition : additions.entrySet()) {
            updated.merge(addition.getKey(), addition.getValue(), SeasonTally::plus);
        }
        return new TallyLedger(updated);
    }

    public Optional<SeasonTally> tallyOf(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        SeasonTally tally = tallies.get(id);
        return Optional.ofNullable(tally);
    }

    public SortedMap<PlayerId, SeasonTally> entries() {
        return tallies;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof TallyLedger ledger && tallies.equals(ledger.tallies);
    }

    @Override
    public int hashCode() {
        return tallies.hashCode();
    }

    @Override
    public String toString() {
        return "TallyLedger" + tallies;
    }
}
