package org.tasktelemetry.matchsimulator.coach.reading;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;

class PlayedTimeTest {

    private static final int REGULATION_SECONDS = MatchPeriod.REGULATION_SECONDS;
    private static final int EXTRA_TIME_SECONDS = MatchPeriod.EXTRA_TIME_SECONDS;

    @Test
    void theFirstHalfIsCappedAtTheRegulationLengthSoStoppageTimeDoesNotLeakIn() {
        PlayedTime inStoppage = PlayedTime.at(new MatchTime(MatchPeriod.FIRST_HALF, REGULATION_SECONDS + 90));

        assertThat(inStoppage.seconds()).isEqualTo(REGULATION_SECONDS);
    }

    @Test
    void theSecondHalfStartsFromTheEndOfTheFirstRegulationHalf() {
        PlayedTime atKickOff = PlayedTime.at(new MatchTime(MatchPeriod.SECOND_HALF, 0));
        PlayedTime later = PlayedTime.at(new MatchTime(MatchPeriod.SECOND_HALF, 120));

        assertThat(atKickOff.seconds()).isEqualTo(REGULATION_SECONDS);
        assertThat(later.seconds()).isEqualTo(REGULATION_SECONDS + 120);
    }

    @Test
    void theFirstExtraTimeHalfCountsFromNinetyMinutes() {
        PlayedTime atStart = PlayedTime.at(new MatchTime(MatchPeriod.EXTRA_TIME_FIRST_HALF, 0));
        PlayedTime later = PlayedTime.at(new MatchTime(MatchPeriod.EXTRA_TIME_FIRST_HALF, 300));

        assertThat(atStart.seconds()).isEqualTo(2 * REGULATION_SECONDS);
        assertThat(later.seconds()).isEqualTo(2 * REGULATION_SECONDS + 300);
    }

    @Test
    void theSecondExtraTimeHalfCountsFromOneHundredAndFiveMinutes() {
        PlayedTime atStart = PlayedTime.at(new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF, 0));
        PlayedTime later = PlayedTime.at(new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF, 300));

        assertThat(atStart.seconds()).isEqualTo(2 * REGULATION_SECONDS + EXTRA_TIME_SECONDS);
        assertThat(later.seconds()).isEqualTo(2 * REGULATION_SECONDS + EXTRA_TIME_SECONDS + 300);
    }

    @Test
    void eachExtraTimeHalfIsCappedAtFifteenMinutesSoStoppageTimeDoesNotLeakIn() {
        PlayedTime firstHalf = PlayedTime.at(new MatchTime(MatchPeriod.EXTRA_TIME_FIRST_HALF,
                EXTRA_TIME_SECONDS + 60));
        PlayedTime secondHalf = PlayedTime.at(new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF,
                EXTRA_TIME_SECONDS + 60));

        assertThat(firstHalf.seconds()).isEqualTo(2 * REGULATION_SECONDS + EXTRA_TIME_SECONDS);
        assertThat(secondHalf.seconds()).isEqualTo(2 * REGULATION_SECONDS + 2 * EXTRA_TIME_SECONDS);
    }

    @Test
    void theSecondsSinceAnEarlierInstantAreTheirDifference() {
        PlayedTime earlier = PlayedTime.at(new MatchTime(MatchPeriod.SECOND_HALF, REGULATION_SECONDS - 60));
        PlayedTime later = PlayedTime.at(new MatchTime(MatchPeriod.EXTRA_TIME_FIRST_HALF, 60));

        assertThat(later.secondsSince(earlier)).isEqualTo(120);
    }
}
