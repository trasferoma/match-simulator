package org.tasktelemetry.matchsimulator.coach.reading;

import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;

public record PlayedTime(int seconds) {

    private static final int REGULATION_END_SECONDS = 2 * MatchPeriod.REGULATION_SECONDS;
    private static final int EXTRA_TIME_FIRST_HALF_END_SECONDS = REGULATION_END_SECONDS
            + MatchPeriod.EXTRA_TIME_SECONDS;

    public PlayedTime {
        if (seconds < 0) {
            throw new IllegalArgumentException("played time must not be negative, was " + seconds);
        }
    }

    public static PlayedTime kickOff() {
        return new PlayedTime(0);
    }

    public static PlayedTime at(MatchTime time) {
        int secondsIntoHalf = time.seconds();
        return switch (time.period()) {
            case SECOND_HALF -> new PlayedTime(MatchPeriod.REGULATION_SECONDS + secondsIntoHalf);
            case EXTRA_TIME_FIRST_HALF -> withinExtraTimeHalf(REGULATION_END_SECONDS, secondsIntoHalf);
            case EXTRA_TIME_SECOND_HALF -> withinExtraTimeHalf(EXTRA_TIME_FIRST_HALF_END_SECONDS, secondsIntoHalf);
            default -> cappedAt(MatchPeriod.REGULATION_SECONDS, secondsIntoHalf);
        };
    }

    public int secondsSince(PlayedTime earlier) {
        return seconds - earlier.seconds;
    }

    private static PlayedTime cappedAt(int limit, int seconds) {
        int cappedSeconds = Math.min(seconds, limit);
        return new PlayedTime(cappedSeconds);
    }

    private static PlayedTime withinExtraTimeHalf(int secondsBeforeTheHalf, int secondsIntoHalf) {
        int secondsWithinTheHalf = Math.min(secondsIntoHalf, MatchPeriod.EXTRA_TIME_SECONDS);
        return new PlayedTime(secondsBeforeTheHalf + secondsWithinTheHalf);
    }
}
