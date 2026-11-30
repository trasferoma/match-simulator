package org.tasktelemetry.matchsimulator.narration.field;

import java.time.Duration;
import java.util.Objects;

public record FieldPace(
        double millisPerGameSecond,
        Duration fullMatchMoveMinimum,
        Duration fullMatchMoveMaximum,
        Duration replayEventMove,
        Duration replayStepPause,
        Duration replayOpeningPause,
        Duration afterChancePause) {

    public FieldPace {
        requireAboveZero("millisPerGameSecond", millisPerGameSecond);
        requireNotNegative("fullMatchMoveMinimum", fullMatchMoveMinimum);
        requireNotNegative("fullMatchMoveMaximum", fullMatchMoveMaximum);
        requireMinimumNotAboveMaximum(fullMatchMoveMinimum, fullMatchMoveMaximum);
        requireNotNegative("replayEventMove", replayEventMove);
        requireNotNegative("replayStepPause", replayStepPause);
        requireNotNegative("replayOpeningPause", replayOpeningPause);
        requireNotNegative("afterChancePause", afterChancePause);
    }

    public static FieldPace defaults() {
        double millisPerGameSecond = 28.0;
        Duration fullMatchMoveMinimum = Duration.ofMillis(220);
        Duration fullMatchMoveMaximum = Duration.ofMillis(1300);
        Duration replayEventMove = Duration.ofMillis(1200);
        Duration replayStepPause = Duration.ofMillis(350);
        Duration replayOpeningPause = Duration.ofMillis(700);
        Duration afterChancePause = Duration.ofMillis(1500);
        return new FieldPace(millisPerGameSecond, fullMatchMoveMinimum, fullMatchMoveMaximum, replayEventMove,
                replayStepPause, replayOpeningPause, afterChancePause);
    }

    public Duration fullMatchMoveOf(int durationSeconds) {
        if (durationSeconds < 0) {
            throw new IllegalArgumentException("game duration must not be negative, was " + durationSeconds);
        }
        long proportionalMillis = Math.round(durationSeconds * millisPerGameSecond);
        long minimumMillis = fullMatchMoveMinimum.toMillis();
        long maximumMillis = fullMatchMoveMaximum.toMillis();
        long atLeastTheMinimum = Math.max(minimumMillis, proportionalMillis);
        long limitedMillis = Math.min(maximumMillis, atLeastTheMinimum);
        return Duration.ofMillis(limitedMillis);
    }

    private static void requireAboveZero(String parameter, double value) {
        boolean isAboveZeroAndFinite = value > 0.0 && !Double.isInfinite(value);
        if (!isAboveZeroAndFinite) {
            throw new IllegalArgumentException(
                    "pace parameter " + parameter + " must be finite and above zero, was " + value);
        }
    }

    private static void requireNotNegative(String parameter, Duration duration) {
        Objects.requireNonNull(duration, "pace parameter " + parameter + " must not be null");
        if (duration.isNegative()) {
            throw new IllegalArgumentException(
                    "pace parameter " + parameter + " must not be negative, was " + duration);
        }
    }

    private static void requireMinimumNotAboveMaximum(Duration minimum, Duration maximum) {
        if (minimum.compareTo(maximum) > 0) {
            throw new IllegalArgumentException("pace parameter fullMatchMoveMinimum " + minimum
                    + " must not be above fullMatchMoveMaximum " + maximum);
        }
    }
}
