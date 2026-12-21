package org.tasktelemetry.matchsimulator.league.market.lot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MarketLotScheduleTest {

    private static final int NO_LOT = 0;

    @ParameterizedTest
    @CsvSource({
            "0, 0", "1, 0", "5, 0", "6, 1", "7, 0", "12, 2", "30, 5", "32, 0", "33, 0", "36, 0", "38, 0"
    })
    void aLotFollowsEveryMultipleOfTheIntervalThatLeavesRoomForTheNextOne(int closedRounds, int expectedLot) {
        MarketLotSchedule schedule = scheduleOf(6, 5);

        OptionalInt lot = schedule.lotNumberAfter(closedRounds, 38);

        assertThat(lot.orElse(NO_LOT)).isEqualTo(expectedLot);
    }

    @ParameterizedTest
    @CsvSource({"5, 1", "10, 2", "25, 5", "26, 0", "30, 0"})
    void theIntervalAndTheSeasonLengthComeFromTheProfile(int closedRounds, int expectedLot) {
        MarketLotSchedule schedule = scheduleOf(5, 5);

        OptionalInt lot = schedule.lotNumberAfter(closedRounds, 30);

        assertThat(lot.orElse(NO_LOT)).isEqualTo(expectedLot);
    }

    @Test
    void aLotWithNoPlayersNeverHappens() {
        MarketLotSchedule schedule = scheduleOf(6, 0);

        OptionalInt lot = schedule.lotNumberAfter(6, 38);

        assertThat(lot).isEmpty();
    }

    @Test
    void invalidRoundCountsAreRejected() {
        MarketLotSchedule schedule = scheduleOf(6, 5);

        assertThatIllegalArgumentException().isThrownBy(() -> schedule.lotNumberAfter(-1, 38));
        assertThatIllegalArgumentException().isThrownBy(() -> schedule.lotNumberAfter(39, 38));
        assertThatIllegalArgumentException().isThrownBy(() -> schedule.lotNumberAfter(0, 0));
    }

    @Test
    void aMissingProfileIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> MarketLotSchedule.of(null));
    }

    private static MarketLotSchedule scheduleOf(int roundsBetweenLots, int playersPerSeries) {
        MarketLotProfile profile = new MarketLotProfile(roundsBetweenLots, playersPerSeries);
        return MarketLotSchedule.of(profile);
    }
}
