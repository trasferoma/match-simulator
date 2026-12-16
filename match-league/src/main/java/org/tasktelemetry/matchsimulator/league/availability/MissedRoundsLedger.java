package org.tasktelemetry.matchsimulator.league.availability;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public final class MissedRoundsLedger {

    public static final MissedRoundsLedger EMPTY = withoutEntries();

    private static final int NO_ROUNDS = 0;

    private final SortedMap<PlayerId, Integer> missedRounds;

    private MissedRoundsLedger(SortedMap<PlayerId, Integer> missedRounds) {
        this.missedRounds = Collections.unmodifiableSortedMap(missedRounds);
    }

    private static MissedRoundsLedger withoutEntries() {
        SortedMap<PlayerId, Integer> noEntries = new TreeMap<>();
        return new MissedRoundsLedger(noEntries);
    }

    public static MissedRoundsLedger of(Map<PlayerId, Integer> entries) {
        Objects.requireNonNull(entries, "missed rounds entries must not be null");
        SortedMap<PlayerId, Integer> sorted = new TreeMap<>();
        for (Map.Entry<PlayerId, Integer> entry : entries.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "missed rounds entries must not contain a null key");
            Integer rounds = Objects.requireNonNull(entry.getValue(),
                    "missed rounds entries must not contain a null value");
            requirePositive(entry.getKey(), rounds);
            sorted.put(entry.getKey(), rounds);
        }
        return new MissedRoundsLedger(sorted);
    }

    public int roundsMissedBy(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        return missedRounds.getOrDefault(id, NO_ROUNDS);
    }

    public MissedRoundsLedger withRound(Absences absencesOfTheClosedRound, Collection<PlayerId> userPlayerIds,
            int round) {
        Objects.requireNonNull(absencesOfTheClosedRound, "absences of the closed round must not be null");
        Objects.requireNonNull(userPlayerIds, "user player ids must not be null");
        SortedMap<PlayerId, Integer> updated = new TreeMap<>(missedRounds);
        for (Absences.Entry entry : absencesOfTheClosedRound.entries()) {
            if (isUserPlayerAbsentAt(entry, userPlayerIds, round)) {
                PlayerId id = entry.playerId();
                int roundsSoFar = roundsMissedBy(id);
                updated.put(id, roundsSoFar + 1);
            }
        }
        return new MissedRoundsLedger(updated);
    }

    public SortedMap<PlayerId, Integer> entries() {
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

    private static boolean isUserPlayerAbsentAt(Absences.Entry entry, Collection<PlayerId> userPlayerIds,
            int round) {
        boolean ofTheUserTeam = userPlayerIds.contains(entry.playerId());
        return ofTheUserTeam && entry.absence().isAbsentAt(round);
    }

    private static void requirePositive(PlayerId id, int rounds) {
        if (rounds <= NO_ROUNDS) {
            throw new IllegalArgumentException("missed rounds must be positive, found " + rounds + " for "
                    + id);
        }
    }
}
