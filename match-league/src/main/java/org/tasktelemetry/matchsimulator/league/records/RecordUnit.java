package org.tasktelemetry.matchsimulator.league.records;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;

public enum RecordUnit {
    COUNT,
    MATCH_TIME,
    POSSESSION_TENTHS_OF_PERCENT,
    EXPECTED_GOALS_HUNDREDTHS,
    RATING_TENTHS,
    MONEY_THOUSANDS,
    POSITION,
    CUP_ROUNDS;

    private static final List<MatchPeriod> HALVES_IN_PLAY_ORDER = List.of(
            MatchPeriod.FIRST_HALF,
            MatchPeriod.SECOND_HALF,
            MatchPeriod.EXTRA_TIME_FIRST_HALF,
            MatchPeriod.EXTRA_TIME_SECOND_HALF);
    private static final int VALUES_PER_HALF = 10_000;
    private static final double TENTHS_OF_PERCENT_PER_WHOLE = 1000.0;
    private static final double HUNDREDTHS_PER_GOAL = 100.0;

    public static int valueOfInstant(MatchTime time) {
        Objects.requireNonNull(time, "match time must not be null");
        int halfOrder = HALVES_IN_PLAY_ORDER.indexOf(time.period()) + 1;
        return halfOrder * VALUES_PER_HALF + time.seconds();
    }

    public static int valueOfPossession(double share) {
        return (int) Math.round(share * TENTHS_OF_PERCENT_PER_WHOLE);
    }

    public static int valueOfExpectedGoals(double expectedGoals) {
        return (int) Math.round(expectedGoals * HUNDREDTHS_PER_GOAL);
    }

    public static MatchTime instantOf(int value) {
        int halfOrder = value / VALUES_PER_HALF;
        MatchPeriod period = HALVES_IN_PLAY_ORDER.get(halfOrder - 1);
        int seconds = value % VALUES_PER_HALF;
        return new MatchTime(period, seconds);
    }
}
