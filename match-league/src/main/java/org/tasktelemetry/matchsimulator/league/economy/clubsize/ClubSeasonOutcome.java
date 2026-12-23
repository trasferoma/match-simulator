package org.tasktelemetry.matchsimulator.league.economy.clubsize;

public record ClubSeasonOutcome(int expectedPosition, int finalPosition, int promotionPlaces, boolean promoted,
        boolean stayedInLowestSeries) {

    public static final int NO_EXPECTATION = 0;

    private static final int FIRST_POSITION = 1;

    public ClubSeasonOutcome {
        requireValidExpectedPosition(expectedPosition);
        requireValidFinalPosition(finalPosition);
        requireValidPromotionPlaces(promotionPlaces);
        requirePromotedAndStayedInLowestSeriesNotTogether(promoted, stayedInLowestSeries);
    }

    public static ClubSeasonOutcome withoutExpectation(int finalPosition, int promotionPlaces, boolean promoted,
            boolean stayedInLowestSeries) {
        return new ClubSeasonOutcome(NO_EXPECTATION, finalPosition, promotionPlaces, promoted,
                stayedInLowestSeries);
    }

    public boolean hasExpectation() {
        return expectedPosition != NO_EXPECTATION;
    }

    private static void requireValidExpectedPosition(int expectedPosition) {
        if (expectedPosition != NO_EXPECTATION && expectedPosition < FIRST_POSITION) {
            throw new IllegalArgumentException("expected position must be at least " + FIRST_POSITION
                    + " or " + NO_EXPECTATION + " for no expectation, found " + expectedPosition);
        }
    }

    private static void requireValidFinalPosition(int finalPosition) {
        if (finalPosition < FIRST_POSITION) {
            throw new IllegalArgumentException("final position must be at least " + FIRST_POSITION
                    + ", found " + finalPosition);
        }
    }

    private static void requireValidPromotionPlaces(int promotionPlaces) {
        if (promotionPlaces < 0) {
            throw new IllegalArgumentException("promotion places must not be negative, found " + promotionPlaces);
        }
    }

    private static void requirePromotedAndStayedInLowestSeriesNotTogether(boolean promoted,
            boolean stayedInLowestSeries) {
        if (promoted && stayedInLowestSeries) {
            throw new IllegalArgumentException("a club cannot be promoted and stay in the lowest series");
        }
    }
}
