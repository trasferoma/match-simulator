package org.tasktelemetry.matchsimulator.league.tally;

import org.tasktelemetry.matchsimulator.summary.PlayerTally;

public record SeasonTally(int matches, int minutes, int goals, int goalkeeperMinutes, int goalsConceded) {

    public SeasonTally {
        requireAtLeastOneMatch(matches);
        requireNotNegative("minutes", minutes);
        requireNotNegative("goals", goals);
        requireGoalkeeperMinutesWithinMinutes(goalkeeperMinutes, minutes);
        requireNotNegative("goals conceded", goalsConceded);
    }

    public static SeasonTally ofMatch(PlayerTally playerTally) {
        int minutes = playerTally.minutes();
        int goals = playerTally.goals();
        int goalkeeperMinutes = playerTally.goalkeeperMinutes();
        int goalsConceded = playerTally.goalsConceded();
        return new SeasonTally(1, minutes, goals, goalkeeperMinutes, goalsConceded);
    }

    public SeasonTally plus(SeasonTally other) {
        int allMatches = matches + other.matches;
        int allMinutes = minutes + other.minutes;
        int allGoals = goals + other.goals;
        int allGoalkeeperMinutes = goalkeeperMinutes + other.goalkeeperMinutes;
        int allGoalsConceded = goalsConceded + other.goalsConceded;
        return new SeasonTally(allMatches, allMinutes, allGoals, allGoalkeeperMinutes, allGoalsConceded);
    }

    private static void requireAtLeastOneMatch(int matches) {
        if (matches < 1) {
            throw new IllegalArgumentException("season tally matches must be at least 1, was " + matches);
        }
    }

    private static void requireNotNegative(String field, int value) {
        if (value < 0) {
            throw new IllegalArgumentException("season tally " + field + " must not be negative, was " + value);
        }
    }

    private static void requireGoalkeeperMinutesWithinMinutes(int goalkeeperMinutes, int minutes) {
        if (goalkeeperMinutes < 0 || goalkeeperMinutes > minutes) {
            throw new IllegalArgumentException("season tally goalkeeper minutes must be between 0 and the minutes ("
                    + minutes + "), was " + goalkeeperMinutes);
        }
    }
}
