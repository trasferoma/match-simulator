package org.tasktelemetry.matchsimulator.league.leaders;

public record LeadersProfile(int podiumSize, int shownRows, int goalkeeperMinimumMinutesPercent,
        int minutesPerRound) {

    public static final int DEFAULT_PODIUM_SIZE = 3;
    private static final int DEFAULT_SHOWN_ROWS = 10;
    private static final int DEFAULT_GOALKEEPER_MINIMUM_MINUTES_PERCENT = 50;
    private static final int DEFAULT_MINUTES_PER_ROUND = 90;
    private static final int MAX_PERCENT = 100;

    public LeadersProfile {
        requireAtLeastOnePodiumPlace(podiumSize);
        requireShownRowsCoverThePodium(shownRows, podiumSize);
        requirePercentInRange(goalkeeperMinimumMinutesPercent);
        requirePositiveMinutesPerRound(minutesPerRound);
    }

    public static LeadersProfile defaults() {
        return new LeadersProfile(DEFAULT_PODIUM_SIZE, DEFAULT_SHOWN_ROWS,
                DEFAULT_GOALKEEPER_MINIMUM_MINUTES_PERCENT, DEFAULT_MINUTES_PER_ROUND);
    }

    private static void requireAtLeastOnePodiumPlace(int podiumSize) {
        if (podiumSize < 1) {
            throw new IllegalArgumentException("leaders podium size must be at least 1, was " + podiumSize);
        }
    }

    private static void requireShownRowsCoverThePodium(int shownRows, int podiumSize) {
        if (shownRows < podiumSize) {
            throw new IllegalArgumentException("leaders shown rows must be at least the podium size ("
                    + podiumSize + "), was " + shownRows);
        }
    }

    private static void requirePercentInRange(int percent) {
        if (percent < 1 || percent > MAX_PERCENT) {
            throw new IllegalArgumentException("leaders goalkeeper minimum minutes percent must be between 1 and "
                    + MAX_PERCENT + ", was " + percent);
        }
    }

    private static void requirePositiveMinutesPerRound(int minutesPerRound) {
        if (minutesPerRound < 1) {
            throw new IllegalArgumentException(
                    "leaders minutes per round must be at least 1, was " + minutesPerRound);
        }
    }
}
