package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public record FatigueMeterConfig(List<Integer> checkpointMinutes, int lowStaminaBelow, int highStaminaFrom,
        int lateExhaustionMinute) {

    public FatigueMeterConfig {
        Objects.requireNonNull(checkpointMinutes, "checkpoint minutes must not be null");
        checkpointMinutes = List.copyOf(checkpointMinutes);
        requireAscendingPositiveMinutes(checkpointMinutes);
        requireTiersInScale(lowStaminaBelow, highStaminaFrom);
        if (lateExhaustionMinute < 1) {
            throw new IllegalArgumentException("late exhaustion minute must be positive, was " + lateExhaustionMinute);
        }
    }

    public static FatigueMeterConfig defaults() {
        List<Integer> checkpointMinutes = List.of(15, 30, 45, 60, 70, 75, 80, 90);
        int lowStaminaBelow = 60;
        int highStaminaFrom = 75;
        int lateExhaustionMinute = 75;
        return new FatigueMeterConfig(checkpointMinutes, lowStaminaBelow, highStaminaFrom, lateExhaustionMinute);
    }

    private static void requireAscendingPositiveMinutes(List<Integer> minutes) {
        if (minutes.isEmpty()) {
            throw new IllegalArgumentException("at least one checkpoint minute is needed");
        }
        int previous = 0;
        for (int minute : minutes) {
            if (minute <= previous) {
                throw new IllegalArgumentException("checkpoint minutes must be positive and strictly ascending, got "
                        + minutes);
            }
            previous = minute;
        }
    }

    private static void requireTiersInScale(int lowStaminaBelow, int highStaminaFrom) {
        boolean isOrdered = PlayerAttributes.MIN_VALUE < lowStaminaBelow && lowStaminaBelow < highStaminaFrom
                && highStaminaFrom <= PlayerAttributes.MAX_VALUE;
        if (!isOrdered) {
            throw new IllegalArgumentException("stamina tiers must satisfy " + PlayerAttributes.MIN_VALUE
                    + " < low < high <= " + PlayerAttributes.MAX_VALUE + ", got " + lowStaminaBelow + " and "
                    + highStaminaFrom);
        }
    }
}
