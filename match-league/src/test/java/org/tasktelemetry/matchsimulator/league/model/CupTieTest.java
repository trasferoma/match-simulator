package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class CupTieTest {

    @Test
    void fullTimeWinnerIsTheTeamWithMoreGoals() {
        CupTie tie = new CupTie("A", "B", 2, 1, 0, 0, "A", CupDecision.FULL_TIME);

        assertThat(tie.winner()).isEqualTo("A");
        assertThat(tie.loser()).isEqualTo("B");
    }

    @Test
    void awayWinnerIsAcceptedWhenItScoredMore() {
        CupTie tie = new CupTie("A", "B", 0, 1, 0, 0, "B", CupDecision.FULL_TIME);

        assertThat(tie.loser()).isEqualTo("A");
    }

    @Test
    void extraTimeFollowsTheSameRuleAsFullTime() {
        CupTie tie = new CupTie("A", "B", 1, 2, 0, 0, "B", CupDecision.EXTRA_TIME);

        assertThat(tie.decision()).isEqualTo(CupDecision.EXTRA_TIME);
        assertThatThrownBy(() -> new CupTie("A", "B", 1, 2, 0, 0, "A", CupDecision.EXTRA_TIME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("the winner of a cup tie must be the team with more goals, B, found A");
    }

    @Test
    void fullTimeAndExtraTimeWithLevelGoalsAreRejected() {
        assertThatThrownBy(() -> new CupTie("A", "B", 1, 1, 0, 0, "A", CupDecision.FULL_TIME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("the goals of a decided cup tie must differ, found 1-1");
        assertThatThrownBy(() -> new CupTie("A", "B", 0, 0, 0, 0, "B", CupDecision.EXTRA_TIME))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void penaltiesNeedLevelGoalsAndTheWinnerIsWhoScoredMoreInTheShootout() {
        CupTie tie = new CupTie("A", "B", 1, 1, 3, 4, "B", CupDecision.PENALTIES);

        assertThat(tie.winner()).isEqualTo("B");
        assertThat(tie.loser()).isEqualTo("A");
        assertThatThrownBy(() -> new CupTie("A", "B", 1, 1, 3, 4, "A", CupDecision.PENALTIES))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("the winner of a cup tie must be the team with more shootout goals, B, found A");
    }

    @Test
    void penaltiesWithGoalsThatAreNotLevelAreRejected() {
        assertThatThrownBy(() -> new CupTie("A", "B", 2, 1, 4, 3, "A", CupDecision.PENALTIES))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a cup tie decided by penalties is level after play, found 2-1");
    }

    @Test
    void penaltiesWithALevelShootoutAreRejected() {
        assertThatThrownBy(() -> new CupTie("A", "B", 0, 0, 0, 0, "A", CupDecision.PENALTIES))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("the shootout goals of a decided cup tie must differ, found 0-0");
        assertThatThrownBy(() -> new CupTie("A", "B", 0, 0, 4, 4, "A", CupDecision.PENALTIES))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shootoutGoalsOnlyBelongToPenalties() {
        assertThatThrownBy(() -> new CupTie("A", "B", 2, 1, 1, 0, "A", CupDecision.FULL_TIME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a cup tie decided in FULL_TIME has no shootout goals, found 1-0");
        assertThatThrownBy(() -> new CupTie("A", "B", 2, 1, 0, 1, "A", CupDecision.EXTRA_TIME))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theWinnerMustBeOneOfTheTwoTeams() {
        assertThatThrownBy(() -> new CupTie("A", "B", 2, 1, 0, 0, "C", CupDecision.FULL_TIME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("the winner of a cup tie must be A or B, found C");
    }

    @Test
    void namesMustNotBeBlankNorEqual() {
        assertThatThrownBy(() -> new CupTie(" ", "B", 2, 1, 0, 0, "B", CupDecision.FULL_TIME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("cup tie home must not be blank");
        assertThatThrownBy(() -> new CupTie("A", "", 2, 1, 0, 0, "A", CupDecision.FULL_TIME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("cup tie away must not be blank");
        assertThatThrownBy(() -> new CupTie("A", "A", 2, 1, 0, 0, "A", CupDecision.FULL_TIME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a cup tie needs two different teams, found A twice");
    }

    @Test
    void goalsMustNotBeNegative() {
        assertThatThrownBy(() -> new CupTie("A", "B", -1, 1, 0, 0, "B", CupDecision.FULL_TIME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("cup tie home goals must not be negative, found -1");
        assertThatThrownBy(() -> new CupTie("A", "B", 1, 1, 0, -1, "A", CupDecision.PENALTIES))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("cup tie away shootout goals must not be negative, found -1");
    }

    @Test
    void nullComponentsAreRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new CupTie(null, "B", 2, 1, 0, 0, "B", CupDecision.FULL_TIME))
                .withMessage("cup tie home must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new CupTie("A", "B", 2, 1, 0, 0, "A", null))
                .withMessage("cup tie decision must not be null");
    }
}
