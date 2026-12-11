package org.tasktelemetry.matchsimulator.summary;

import java.util.Objects;

public record PlayerTally(String teamName, String playerName, int minutes, int goals, int goalkeeperMinutes,
        int goalsConceded) {

    public PlayerTally {
        Objects.requireNonNull(teamName, "tally team name must not be null");
        Objects.requireNonNull(playerName, "tally player name must not be null");
        requireNotBlank("team name", teamName);
        requireNotBlank("player name", playerName);
        requireNotNegative("minutes", minutes);
        requireNotNegative("goals", goals);
        requireGoalkeeperMinutesWithinMinutes(goalkeeperMinutes, minutes);
        requireNotNegative("goals conceded", goalsConceded);
    }

    private static void requireNotBlank(String field, String value) {
        if (value.isBlank()) {
            throw new IllegalArgumentException("tally " + field + " must not be blank");
        }
    }

    private static void requireNotNegative(String field, int value) {
        if (value < 0) {
            throw new IllegalArgumentException("tally " + field + " must not be negative, was " + value);
        }
    }

    private static void requireGoalkeeperMinutesWithinMinutes(int goalkeeperMinutes, int minutes) {
        if (goalkeeperMinutes < 0 || goalkeeperMinutes > minutes) {
            throw new IllegalArgumentException("tally goalkeeper minutes must be between 0 and the minutes played ("
                    + minutes + "), was " + goalkeeperMinutes);
        }
    }
}
