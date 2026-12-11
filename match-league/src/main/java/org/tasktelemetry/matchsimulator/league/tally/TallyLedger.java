package org.tasktelemetry.matchsimulator.league.tally;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.summary.MatchTallies;
import org.tasktelemetry.matchsimulator.summary.PlayerTally;

public final class TallyLedger {

    public static final TallyLedger EMPTY = withoutEntries();

    private final SortedMap<PlayerKey, SeasonTally> tallies;

    private TallyLedger(SortedMap<PlayerKey, SeasonTally> tallies) {
        this.tallies = Collections.unmodifiableSortedMap(tallies);
    }

    private static TallyLedger withoutEntries() {
        SortedMap<PlayerKey, SeasonTally> noEntries = new TreeMap<>();
        return new TallyLedger(noEntries);
    }

    public static TallyLedger of(Map<PlayerKey, SeasonTally> entries) {
        Objects.requireNonNull(entries, "ledger entries must not be null");
        SortedMap<PlayerKey, SeasonTally> sorted = new TreeMap<>();
        for (Map.Entry<PlayerKey, SeasonTally> entry : entries.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "ledger entries must not contain a null key");
            Objects.requireNonNull(entry.getValue(), "ledger entries must not contain a null value");
            sorted.put(entry.getKey(), entry.getValue());
        }
        return new TallyLedger(sorted);
    }

    public TallyLedger withMatch(MatchTallies match) {
        Objects.requireNonNull(match, "match tallies must not be null");
        SortedMap<PlayerKey, SeasonTally> updated = new TreeMap<>(tallies);
        addTo(updated, match.home());
        addTo(updated, match.away());
        return new TallyLedger(updated);
    }

    public Optional<SeasonTally> tallyOf(PlayerKey key) {
        Objects.requireNonNull(key, "player key must not be null");
        SeasonTally tally = tallies.get(key);
        return Optional.ofNullable(tally);
    }

    public SortedMap<PlayerKey, SeasonTally> entries() {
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

    private static void addTo(SortedMap<PlayerKey, SeasonTally> updated, List<PlayerTally> playerTallies) {
        for (PlayerTally playerTally : playerTallies) {
            PlayerKey key = new PlayerKey(playerTally.teamName(), playerTally.playerName());
            SeasonTally singleMatch = singleMatchOf(playerTally);
            updated.merge(key, singleMatch, SeasonTally::plus);
        }
    }

    private static SeasonTally singleMatchOf(PlayerTally playerTally) {
        int minutes = playerTally.minutes();
        int goals = playerTally.goals();
        int goalkeeperMinutes = playerTally.goalkeeperMinutes();
        int goalsConceded = playerTally.goalsConceded();
        return new SeasonTally(1, minutes, goals, goalkeeperMinutes, goalsConceded);
    }
}
