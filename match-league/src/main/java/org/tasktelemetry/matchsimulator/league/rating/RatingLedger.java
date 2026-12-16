package org.tasktelemetry.matchsimulator.league.rating;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public final class RatingLedger {

    public static final RatingLedger EMPTY = withoutEntries();

    private final SortedMap<PlayerId, SeasonPerformance> performances;

    private RatingLedger(SortedMap<PlayerId, SeasonPerformance> performances) {
        this.performances = Collections.unmodifiableSortedMap(performances);
    }

    private static RatingLedger withoutEntries() {
        SortedMap<PlayerId, SeasonPerformance> noEntries = new TreeMap<>();
        return new RatingLedger(noEntries);
    }

    public static RatingLedger of(Map<PlayerId, SeasonPerformance> entries) {
        Objects.requireNonNull(entries, "ledger entries must not be null");
        SortedMap<PlayerId, SeasonPerformance> sorted = new TreeMap<>();
        for (Map.Entry<PlayerId, SeasonPerformance> entry : entries.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "ledger entries must not contain a null key");
            Objects.requireNonNull(entry.getValue(), "ledger entries must not contain a null value");
            sorted.put(entry.getKey(), entry.getValue());
        }
        return new RatingLedger(sorted);
    }

    public RatingLedger withPerformance(PlayerId id, SeasonPerformance performance) {
        Objects.requireNonNull(id, "player id must not be null");
        Objects.requireNonNull(performance, "performance must not be null");
        Map<PlayerId, SeasonPerformance> single = Collections.singletonMap(id, performance);
        return withPerformances(single);
    }

    public RatingLedger withPerformances(Map<PlayerId, SeasonPerformance> additions) {
        Objects.requireNonNull(additions, "performances must not be null");
        SortedMap<PlayerId, SeasonPerformance> updated = new TreeMap<>(performances);
        for (Map.Entry<PlayerId, SeasonPerformance> addition : additions.entrySet()) {
            updated.merge(addition.getKey(), addition.getValue(), SeasonPerformance::plus);
        }
        return new RatingLedger(updated);
    }

    public Optional<SeasonPerformance> performanceOf(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        SeasonPerformance performance = performances.get(id);
        return Optional.ofNullable(performance);
    }

    public OptionalInt teamMeanTenths(Collection<PlayerId> playerIds, int minimumMinutes) {
        Objects.requireNonNull(playerIds, "player ids must not be null");
        Optional<SeasonPerformance> teamTotal = performances.entrySet().stream()
                .filter(entry -> playerIds.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .filter(performance -> performance.minutes() >= minimumMinutes)
                .reduce(SeasonPerformance::plus);
        if (teamTotal.isEmpty()) {
            return OptionalInt.empty();
        }
        int mean = teamTotal.get().averageTenths();
        return OptionalInt.of(mean);
    }

    public SortedMap<PlayerId, SeasonPerformance> entries() {
        return performances;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof RatingLedger ledger && performances.equals(ledger.performances);
    }

    @Override
    public int hashCode() {
        return performances.hashCode();
    }

    @Override
    public String toString() {
        return "RatingLedger" + performances;
    }
}
