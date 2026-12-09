package org.tasktelemetry.matchsimulator.summary;

import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;

public record RatingProfile(int baseTenths, int lowestTenths, int highestTenths, int minimumRatedMinutes,
        int cleanSheetMinutes, int goalTenths, int assistTenths, int shotSavedTenths, int saveTenths,
        int ballWonTenths, int dribbleTenths, int lightFoulTenths, int hardFoulTenths, int recklessFoulTenths,
        int yellowCardTenths, int dismissalTenths, int offsideTenths, int cleanSheetTenths,
        int goalConcededTenths, int winTenths, int lossTenths) {

    public RatingProfile {
        requireScaleInsideRatingScale(lowestTenths, highestTenths);
        requireBaseInsideScale(baseTenths, lowestTenths, highestTenths);
        requirePositive("minimum rated minutes", minimumRatedMinutes);
        requirePositive("clean sheet minutes", cleanSheetMinutes);
    }

    public static RatingProfile defaults() {
        int baseTenths = 60;
        int lowestTenths = PlayerRating.MIN_RATING_TENTHS;
        int highestTenths = PlayerRating.MAX_RATING_TENTHS;
        int minimumRatedMinutes = 20;
        int cleanSheetMinutes = 60;
        int goalTenths = 10;
        int assistTenths = 5;
        int shotSavedTenths = 0;
        int saveTenths = 1;
        int ballWonTenths = 1;
        int dribbleTenths = 0;
        int lightFoulTenths = -3;
        int hardFoulTenths = -4;
        int recklessFoulTenths = -6;
        int yellowCardTenths = -4;
        int dismissalTenths = -15;
        int offsideTenths = -2;
        int cleanSheetTenths = 5;
        int goalConcededTenths = -3;
        int winTenths = 2;
        int lossTenths = -2;
        return new RatingProfile(baseTenths, lowestTenths, highestTenths, minimumRatedMinutes, cleanSheetMinutes,
                goalTenths, assistTenths, shotSavedTenths, saveTenths, ballWonTenths, dribbleTenths,
                lightFoulTenths, hardFoulTenths, recklessFoulTenths, yellowCardTenths, dismissalTenths,
                offsideTenths, cleanSheetTenths, goalConcededTenths, winTenths, lossTenths);
    }

    public int foulTenthsOf(FoulSeverity severity) {
        return switch (severity) {
            case LIGHT -> lightFoulTenths;
            case HARD -> hardFoulTenths;
            case RECKLESS -> recklessFoulTenths;
        };
    }

    private static void requireScaleInsideRatingScale(int lowestTenths, int highestTenths) {
        if (lowestTenths < PlayerRating.MIN_RATING_TENTHS || highestTenths > PlayerRating.MAX_RATING_TENTHS
                || lowestTenths > highestTenths) {
            throw new IllegalArgumentException("rating limits must lie within " + PlayerRating.MIN_RATING_TENTHS
                    + " and " + PlayerRating.MAX_RATING_TENTHS + " tenths, were " + lowestTenths + " and "
                    + highestTenths);
        }
    }

    private static void requireBaseInsideScale(int baseTenths, int lowestTenths, int highestTenths) {
        if (baseTenths < lowestTenths || baseTenths > highestTenths) {
            throw new IllegalArgumentException("base rating must lie within the rating limits, was " + baseTenths);
        }
    }

    private static void requirePositive(String field, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(field + " must be positive, was " + value);
        }
    }
}
