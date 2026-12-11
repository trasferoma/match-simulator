package org.tasktelemetry.matchsimulator.league.management;

public record SeasonObjective(int expectedPosition, int targetPosition, int groupSize) {

    public SeasonObjective {
        requireExpectedPositionAtLeastOne(expectedPosition);
        requireTargetNotBeforeExpected(targetPosition, expectedPosition);
        requireGroupAtLeastTarget(groupSize, targetPosition);
    }

    public boolean isReachedBy(int position) {
        requirePositionAtLeastOne(position);
        return position <= targetPosition;
    }

    private static void requireExpectedPositionAtLeastOne(int expectedPosition) {
        if (expectedPosition < 1) {
            throw new IllegalArgumentException("expected position must be at least 1, found " + expectedPosition);
        }
    }

    private static void requireTargetNotBeforeExpected(int targetPosition, int expectedPosition) {
        if (targetPosition < expectedPosition) {
            throw new IllegalArgumentException("target position must not be before the expected position "
                    + expectedPosition + ", found " + targetPosition);
        }
    }

    private static void requireGroupAtLeastTarget(int groupSize, int targetPosition) {
        if (groupSize < targetPosition) {
            throw new IllegalArgumentException("group size must not be below the target position "
                    + targetPosition + ", found " + groupSize);
        }
    }

    private static void requirePositionAtLeastOne(int position) {
        if (position < 1) {
            throw new IllegalArgumentException("position must be at least 1, found " + position);
        }
    }
}
