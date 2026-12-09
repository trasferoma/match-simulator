package org.tasktelemetry.matchsimulator.league.rating;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

public final class RatingLedger {

    public static final RatingLedger EMPTY = withoutEntries();

    private final SortedMap<PlayerKey, SeasonPerformance> performances;

    private RatingLedger(SortedMap<PlayerKey, SeasonPerformance> performances) {
        this.performances = Collections.unmodifiableSortedMap(performances);
    }

    private static RatingLedger withoutEntries() {
        SortedMap<PlayerKey, SeasonPerformance> noEntries = new TreeMap<>();
        return new RatingLedger(noEntries);
    }

    public static RatingLedger of(Map<PlayerKey, SeasonPerformance> entries) {
        Objects.requireNonNull(entries, "ledger entries must not be null");
        SortedMap<PlayerKey, SeasonPerformance> sorted = new TreeMap<>();
        for (Map.Entry<PlayerKey, SeasonPerformance> entry : entries.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "ledger entries must not contain a null key");
            Objects.requireNonNull(entry.getValue(), "ledger entries must not contain a null value");
            sorted.put(entry.getKey(), entry.getValue());
        }
        return new RatingLedger(sorted);
    }

    public RatingLedger withMatch(MatchRatings match) {
        Objects.requireNonNull(match, "match ratings must not be null");
        SortedMap<PlayerKey, SeasonPerformance> updated = new TreeMap<>(performances);
        addTo(updated, match.home());
        addTo(updated, match.away());
        return new RatingLedger(updated);
    }

    public Optional<SeasonPerformance> performanceOf(PlayerKey key) {
        Objects.requireNonNull(key, "player key must not be null");
        SeasonPerformance performance = performances.get(key);
        return Optional.ofNullable(performance);
    }

    public OptionalInt teamMeanTenths(String teamName, int minimumMinutes) {
        Objects.requireNonNull(teamName, "team name must not be null");
        Optional<SeasonPerformance> teamTotal = performances.entrySet().stream()
                .filter(entry -> entry.getKey().teamName().equals(teamName))
                .map(Map.Entry::getValue)
                .filter(performance -> performance.minutes() >= minimumMinutes)
                .reduce(SeasonPerformance::plus);
        if (teamTotal.isEmpty()) {
            return OptionalInt.empty();
        }
        int mean = teamTotal.get().averageTenths();
        return OptionalInt.of(mean);
    }

    public SortedMap<PlayerKey, SeasonPerformance> entries() {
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

    private static void addTo(SortedMap<PlayerKey, SeasonPerformance> updated, List<PlayerRating> ratings) {
        for (PlayerRating rating : ratings) {
            PlayerKey key = new PlayerKey(rating.teamName(), rating.playerName());
            SeasonPerformance singleMatch = singleMatchOf(rating);
            updated.merge(key, singleMatch, SeasonPerformance::plus);
        }
    }

    private static SeasonPerformance singleMatchOf(PlayerRating rating) {
        long ratingMinutes = (long) rating.ratingTenths() * rating.minutes();
        return new SeasonPerformance(1, rating.minutes(), ratingMinutes);
    }
}
