package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CupScheduleTest {

    @Test
    void sixtyTeamsOverThirtyEightRoundsGiveSixTurnsSpreadOverTheSeason() {
        CupSchedule schedule = CupSchedule.spreadOver(60, 38);

        assertThat(schedule.turnsAfterRound()).containsExactly(6, 12, 18, 24, 30, 37);
        assertThat(schedule.turnCount()).isEqualTo(6);
        assertThat(schedule.afterRoundOfTurn(1)).isEqualTo(6);
        assertThat(schedule.afterRoundOfTurn(6)).isEqualTo(37);
    }

    @Test
    void twoTeamsPlayOneTurnAndThreeTeamsPlayTwo() {
        assertThat(CupSchedule.spreadOver(2, 38).turnsAfterRound()).containsExactly(37);
        assertThat(CupSchedule.spreadOver(3, 38).turnsAfterRound()).containsExactly(18, 37);
    }

    @ParameterizedTest
    @CsvSource({"2,1", "3,2", "4,2", "5,3", "32,5", "33,6", "60,6"})
    void turnsNeededIsTheSmallestNumberOfTurnsWhosePowerOfTwoCoversTheTeams(int teams, int turns) {
        assertThat(CupSchedule.turnsNeeded(teams)).isEqualTo(turns);
    }

    @Test
    void fewerThanTwoTeamsHaveNoCup() {
        assertThatThrownBy(() -> CupSchedule.turnsNeeded(1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a cup needs at least 2 teams, found 1");
        assertThatThrownBy(() -> CupSchedule.spreadOver(0, 38))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void roundsInsufficientForTheTurnsAreRejectedAndTheMinimumIsAccepted() {
        assertThatThrownBy(() -> CupSchedule.spreadOver(60, 6))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a cup of 6 turns needs at least 7 rounds in the season, found 6");

        assertThat(CupSchedule.spreadOver(60, 7).turnsAfterRound()).containsExactly(1, 2, 3, 4, 5, 6);
    }

    @Test
    void roundsThatDoNotIncreaseStrictlyAreRejected() {
        assertThatThrownBy(() -> new CupSchedule(List.of(5, 5)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("cup turns must follow strictly increasing rounds, found 5 then 5");
        assertThatThrownBy(() -> new CupSchedule(List.of(6, 5)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void roundZeroIsRejected() {
        assertThatThrownBy(() -> new CupSchedule(List.of(0, 3)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a cup turn follows a round numbered from 1, found 0");
    }

    @Test
    void noneHasNoTurns() {
        CupSchedule none = CupSchedule.none();

        assertThat(none.turnCount()).isZero();
        assertThat(none.turnsAfterRound()).isEmpty();
    }

    @Test
    void aTurnOutsideTheScheduleIsRejected() {
        CupSchedule schedule = CupSchedule.spreadOver(4, 10);

        assertThatThrownBy(() -> schedule.afterRoundOfTurn(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> schedule.afterRoundOfTurn(3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("cup turn must be between 1 and 2, was 3");
    }

    @Test
    void theRoundsAreCopiedAndNotModifiable() {
        List<Integer> rounds = new java.util.ArrayList<>(List.of(3, 6));
        CupSchedule schedule = new CupSchedule(rounds);
        rounds.add(9);

        assertThat(schedule.turnsAfterRound()).containsExactly(3, 6);
        assertThatThrownBy(() -> schedule.turnsAfterRound().add(9))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
