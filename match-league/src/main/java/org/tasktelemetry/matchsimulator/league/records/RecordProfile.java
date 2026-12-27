package org.tasktelemetry.matchsimulator.league.records;

import java.util.Objects;

public record RecordProfile(int shortestStreak, int smallestComeback, int smallestCount) {

    private static final int DEFAULT_SHORTEST_STREAK = 3;
    private static final int DEFAULT_SMALLEST_COMEBACK = 1;
    private static final int DEFAULT_SMALLEST_COUNT = 1;
    private static final int SMALLEST_FEWEST_VALUE = 0;
    private static final int NO_MINIMUM = Integer.MIN_VALUE;

    public RecordProfile {
        requireAtLeastOne("shortest streak", shortestStreak);
        requireAtLeastOne("smallest comeback", smallestComeback);
        requireAtLeastOne("smallest count", smallestCount);
    }

    public static RecordProfile defaults() {
        return new RecordProfile(DEFAULT_SHORTEST_STREAK, DEFAULT_SMALLEST_COMEBACK, DEFAULT_SMALLEST_COUNT);
    }

    public boolean admits(RecordKind kind, int value) {
        int minimum = minimumOf(kind);
        return value >= minimum;
    }

    public int minimumOf(RecordKind kind) {
        Objects.requireNonNull(kind, "record kind must not be null");
        if (takesAnyValue(kind)) {
            return NO_MINIMUM;
        }
        if (kind.group() == RecordGroup.STREAK) {
            return shortestStreak;
        }
        if (isComeback(kind)) {
            return smallestComeback;
        }
        if (kind.direction() == RecordDirection.LOWER) {
            return SMALLEST_FEWEST_VALUE;
        }
        return smallestCount;
    }

    private static boolean takesAnyValue(RecordKind kind) {
        return switch (kind) {
            case SEASON_BEST_GOAL_DIFFERENCE, SEASON_WORST_GOAL_DIFFERENCE, HIGHEST_BALANCE, LOWEST_BALANCE -> true;
            default -> isMeasureNotCounted(kind.unit());
        };
    }

    private static boolean isMeasureNotCounted(RecordUnit unit) {
        return unit == RecordUnit.MATCH_TIME || unit == RecordUnit.POSITION || unit == RecordUnit.RATING_TENTHS;
    }

    private static boolean isComeback(RecordKind kind) {
        return kind == RecordKind.BIGGEST_COMEBACK || kind == RecordKind.BIGGEST_COMEBACK_CONCEDED;
    }

    private static void requireAtLeastOne(String name, int value) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, was " + value);
        }
    }
}
