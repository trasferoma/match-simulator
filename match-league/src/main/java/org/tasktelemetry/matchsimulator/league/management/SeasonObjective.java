package org.tasktelemetry.matchsimulator.league.management;

public record SeasonObjective(int expectedPosition, int targetPosition, int groupSize) {

    public SeasonObjective {
        requireExpectedPositionAtLeastOne(expectedPosition);
        requireTargetAtMostOneBeforeExpected(targetPosition, expectedPosition);
        requireTargetAtLeastOne(targetPosition);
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

    private static void requireTargetAtMostOneBeforeExpected(int targetPosition, int expectedPosition) {
        if (targetPosition < expectedPosition - 1) {
            throw new IllegalArgumentException("target position must not be more than one place before the "
                    + "expected position " + expectedPosition + ", found " + targetPosition);
        }
    }

    private static void requireTargetAtLeastOne(int targetPosition) {
        if (targetPosition < 1) {
            throw new IllegalArgumentException("target position must be at least 1, found " + targetPosition);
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
