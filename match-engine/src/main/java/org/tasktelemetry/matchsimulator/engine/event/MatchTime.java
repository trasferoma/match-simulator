package org.tasktelemetry.matchsimulator.engine.event;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;

public record MatchTime(MatchPeriod period, int seconds) {

    public MatchTime {
        Objects.requireNonNull(period, "period must not be null");
        if (!period.isPlayed()) {
            throw new IllegalArgumentException("a match time belongs to a half, but the period is " + period);
        }
        if (seconds < 0) {
            throw new IllegalArgumentException("seconds into the half must not be negative, was " + seconds);
        }
    }

    public int minute() {
        return minutesBeforeThisHalf() + minutesIntoThisHalf();
    }

    public int second() {
        return seconds % MatchPeriod.SECONDS_PER_MINUTE;
    }

    public String display() {
        int intoHalf = minutesIntoThisHalf();
        int halfMinutes = period.lengthSeconds() / MatchPeriod.SECONDS_PER_MINUTE;
        if (intoHalf <= halfMinutes) {
            return minute() + "'";
        }
        int periodEnd = minutesBeforeThisHalf() + halfMinutes;
        int stoppageMinute = intoHalf - halfMinutes;
        return periodEnd + "+" + stoppageMinute + "'";
    }

    private int minutesIntoThisHalf() {
        return seconds / MatchPeriod.SECONDS_PER_MINUTE;
    }

    private int minutesBeforeThisHalf() {
        int regulationMinutes = 2 * MatchPeriod.MINUTES_PER_HALF;
        return switch (period) {
            case FIRST_HALF -> 0;
            case SECOND_HALF -> MatchPeriod.MINUTES_PER_HALF;
            case EXTRA_TIME_FIRST_HALF -> regulationMinutes;
            case EXTRA_TIME_SECOND_HALF -> regulationMinutes + MatchPeriod.EXTRA_TIME_MINUTES_PER_HALF;
            default -> throw new IllegalStateException("a match time belongs to a half, but the period is "
                    + period);
        };
    }
}
