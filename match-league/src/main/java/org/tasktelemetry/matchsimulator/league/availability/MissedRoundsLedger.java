package org.tasktelemetry.matchsimulator.league.availability;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class MissedRoundsLedger {

    public static final MissedRoundsLedger EMPTY = withoutEntries();

    private static final int NO_ROUNDS = 0;

    private final SortedMap<PlayerKey, Integer> missedRounds;

    private MissedRoundsLedger(SortedMap<PlayerKey, Integer> missedRounds) {
        this.missedRounds = Collections.unmodifiableSortedMap(missedRounds);
    }

    private static MissedRoundsLedger withoutEntries() {
        SortedMap<PlayerKey, Integer> noEntries = new TreeMap<>();
        return new MissedRoundsLedger(noEntries);
    }

    public static MissedRoundsLedger of(Map<PlayerKey, Integer> entries) {
        Objects.requireNonNull(entries, "missed rounds entries must not be null");
        SortedMap<PlayerKey, Integer> sorted = new TreeMap<>();
        for (Map.Entry<PlayerKey, Integer> entry : entries.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "missed rounds entries must not contain a null key");
            Integer rounds = Objects.requireNonNull(entry.getValue(),
                    "missed rounds entries must not contain a null value");
            requirePositive(entry.getKey(), rounds);
            sorted.put(entry.getKey(), rounds);
        }
        return new MissedRoundsLedger(sorted);
    }

    public int roundsMissedBy(PlayerKey key) {
        Objects.requireNonNull(key, "player key must not be null");
        return missedRounds.getOrDefault(key, NO_ROUNDS);
    }

    public MissedRoundsLedger withRound(Absences absencesOfTheClosedRound, String userTeam, int round) {
        Objects.requireNonNull(absencesOfTheClosedRound, "absences of the closed round must not be null");
        Objects.requireNonNull(userTeam, "user team must not be null");
        SortedMap<PlayerKey, Integer> updated = new TreeMap<>(missedRounds);
        for (Absences.Entry entry : absencesOfTheClosedRound.entries()) {
            if (isUserPlayerAbsentAt(entry, userTeam, round)) {
                PlayerKey key = new PlayerKey(entry.teamName(), entry.playerName());
                int roundsSoFar = roundsMissedBy(key);
                updated.put(key, roundsSoFar + 1);
            }
        }
        return new MissedRoundsLedger(updated);
    }

    public SortedMap<PlayerKey, Integer> entries() {
        return missedRounds;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof MissedRoundsLedger ledger && missedRounds.equals(ledger.missedRounds);
    }

    @Override
    public int hashCode() {
        return missedRounds.hashCode();
    }

    @Override
    public String toString() {
        return "MissedRoundsLedger" + missedRounds;
    }

    private static boolean isUserPlayerAbsentAt(Absences.Entry entry, String userTeam, int round) {
        boolean ofTheUserTeam = entry.teamName().equals(userTeam);
        return ofTheUserTeam && entry.absence().isAbsentAt(round);
    }

    private static void requirePositive(PlayerKey key, int rounds) {
        if (rounds <= NO_ROUNDS) {
            throw new IllegalArgumentException("missed rounds must be positive, found " + rounds + " for "
                    + key.teamName() + ": " + key.playerName());
        }
    }
}
