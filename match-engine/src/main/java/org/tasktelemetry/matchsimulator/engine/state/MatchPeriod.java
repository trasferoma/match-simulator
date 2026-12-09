package org.tasktelemetry.matchsimulator.engine.state;

public enum MatchPeriod {
    BEFORE_KICK_OFF,
    FIRST_HALF,
    HALF_TIME,
    SECOND_HALF,
    REGULATION_BREAK,
    EXTRA_TIME_FIRST_HALF,
    EXTRA_TIME_BREAK,
    EXTRA_TIME_SECOND_HALF,
    SHOOTOUT,
    FINISHED,
    SUSPENDED;

    public static final int MINUTES_PER_HALF = 45;
    public static final int EXTRA_TIME_MINUTES_PER_HALF = 15;
    public static final int SECONDS_PER_MINUTE = 60;
    public static final int REGULATION_SECONDS = MINUTES_PER_HALF * SECONDS_PER_MINUTE;
    public static final int EXTRA_TIME_SECONDS = EXTRA_TIME_MINUTES_PER_HALF * SECONDS_PER_MINUTE;

    public boolean isPlayed() {
        return this == FIRST_HALF || this == SECOND_HALF || isExtraTime();
    }

    public boolean isExtraTime() {
        return this == EXTRA_TIME_FIRST_HALF || this == EXTRA_TIME_SECOND_HALF;
    }

    public boolean isBreak() {
        return this == HALF_TIME || this == REGULATION_BREAK || this == EXTRA_TIME_BREAK;
    }

    public boolean isInProgress() {
        return isPlayed() || isBreak();
    }

    public boolean isOver() {
        return this == FINISHED || this == SUSPENDED;
    }

    public int lengthSeconds() {
        if (isExtraTime()) {
            return EXTRA_TIME_SECONDS;
        }
        if (isPlayed()) {
            return REGULATION_SECONDS;
        }
        throw new IllegalStateException("only a half has a length, but the period is " + this);
    }

    public MatchPeriod halfAfterBreak() {
        return switch (this) {
            case HALF_TIME -> SECOND_HALF;
            case REGULATION_BREAK -> EXTRA_TIME_FIRST_HALF;
            case EXTRA_TIME_BREAK -> EXTRA_TIME_SECOND_HALF;
            default -> throw new IllegalStateException("only a break is followed by a half, but the period is "
                    + this);
        };
    }
}
