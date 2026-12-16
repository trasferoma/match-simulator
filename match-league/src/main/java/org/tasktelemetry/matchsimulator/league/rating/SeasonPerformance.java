package org.tasktelemetry.matchsimulator.league.rating;

import org.tasktelemetry.matchsimulator.summary.PlayerRating;

public record SeasonPerformance(int matches, int minutes, long ratingMinutesSum) {

    public SeasonPerformance {
        requireAtLeastOneMatch(matches);
        requirePositiveMinutes(minutes);
        requireSumOfRatingsInScale(minutes, ratingMinutesSum);
    }

    public static SeasonPerformance ofMatch(PlayerRating rating) {
        long ratingMinutes = (long) rating.ratingTenths() * rating.minutes();
        return new SeasonPerformance(1, rating.minutes(), ratingMinutes);
    }

    public int averageTenths() {
        long twiceTheSumPlusMinutes = 2 * ratingMinutesSum + minutes;
        long twiceTheMinutes = 2L * minutes;
        return (int) (twiceTheSumPlusMinutes / twiceTheMinutes);
    }

    public SeasonPerformance plus(SeasonPerformance other) {
        int allMatches = matches + other.matches;
        int allMinutes = minutes + other.minutes;
        long allRatingMinutes = ratingMinutesSum + other.ratingMinutesSum;
        return new SeasonPerformance(allMatches, allMinutes, allRatingMinutes);
    }

    private static void requireAtLeastOneMatch(int matches) {
        if (matches < 1) {
            throw new IllegalArgumentException("performance matches must be at least 1, was " + matches);
        }
    }

    private static void requirePositiveMinutes(int minutes) {
        if (minutes < 1) {
            throw new IllegalArgumentException("performance minutes must be positive, was " + minutes);
        }
    }

    private static void requireSumOfRatingsInScale(int minutes, long ratingMinutesSum) {
        long lowest = (long) PlayerRating.MIN_RATING_TENTHS * minutes;
        long highest = (long) PlayerRating.MAX_RATING_TENTHS * minutes;
        if (ratingMinutesSum < lowest || ratingMinutesSum > highest) {
            throw new IllegalArgumentException("performance rating-minutes sum must be between " + lowest + " and "
                    + highest + " for " + minutes + " minutes, was " + ratingMinutesSum);
        }
    }
}
