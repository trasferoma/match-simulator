package org.tasktelemetry.matchsimulator.league.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;

class UserSeasonOutcomeTest {

    private static final CupSummary NO_CUP = new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0);

    @Test
    void anOutcomeKeepsDivisionPositionAndCup() {
        CupSummary winner = new CupSummary(CupResultKind.WINNER, 0, 0);

        UserSeasonOutcome outcome = new UserSeasonOutcome("B", 4, winner);

        assertThat(outcome.division()).isEqualTo("B");
        assertThat(outcome.finalPosition()).isEqualTo(4);
        assertThat(outcome.cup()).isEqualTo(winner);
    }

    @Test
    void aMissingDivisionOrCupIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new UserSeasonOutcome(null, 1, NO_CUP))
                .withMessage("outcome division must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new UserSeasonOutcome("A", 1, null))
                .withMessage("outcome cup summary must not be null");
    }

    @Test
    void anEmptyDivisionIsRejected() {
        assertThatThrownBy(() -> new UserSeasonOutcome("", 1, NO_CUP))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("outcome division must not be blank");
    }

    @Test
    void aPositionBelowOneIsRejectedAndOneIsAccepted() {
        assertThatThrownBy(() -> new UserSeasonOutcome("A", 0, NO_CUP))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("outcome final position starts from 1, was 0");

        assertThat(new UserSeasonOutcome("A", 1, NO_CUP).finalPosition()).isEqualTo(1);
    }

    @Test
    void twoOutcomesWithTheSameValuesAreEqual() {
        assertThat(new UserSeasonOutcome("C", 2, NO_CUP)).isEqualTo(new UserSeasonOutcome("C", 2, NO_CUP));
    }
}
