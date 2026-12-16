package org.tasktelemetry.matchsimulator.league.leaders;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public record GoalkeeperRow(int position, PlayerId playerId, PlayerKey player, int goalsConceded,
        int goalkeeperMinutes, int concededPer90Hundredths, int matches) {

    private static final long MATCH_MINUTES_IN_HUNDREDTHS = 9_000L;

    public GoalkeeperRow {
        Objects.requireNonNull(playerId, "goalkeeper row player id must not be null");
        Objects.requireNonNull(player, "goalkeeper row player must not be null");
        requireAtLeast("position", 1, position);
        requireAtLeast("goals conceded", 0, goalsConceded);
        requireAtLeast("goalkeeper minutes", 1, goalkeeperMinutes);
        requireAtLeast("conceded per 90 hundredths", 0, concededPer90Hundredths);
        requireAtLeast("matches", 1, matches);
    }

    public static int concededPer90Hundredths(int goalsConceded, int goalkeeperMinutes) {
        long doubledScaledGoals = goalsConceded * MATCH_MINUTES_IN_HUNDREDTHS * 2;
        long doubledMinutes = 2L * goalkeeperMinutes;
        long roundedHalfUp = (doubledScaledGoals + goalkeeperMinutes) / doubledMinutes;
        if (roundedHalfUp > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("conceded per 90 hundredths is out of range for " + goalsConceded
                    + " goals conceded in " + goalkeeperMinutes + " goalkeeper minutes");
        }
        return (int) roundedHalfUp;
    }

    private static void requireAtLeast(String field, int minimum, int value) {
        if (value < minimum) {
            throw new IllegalArgumentException(
                    "goalkeeper row " + field + " must be at least " + minimum + ", was " + value);
        }
    }
}
