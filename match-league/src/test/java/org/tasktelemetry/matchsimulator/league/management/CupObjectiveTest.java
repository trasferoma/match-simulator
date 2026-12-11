package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class CupObjectiveTest {

    private static final int SIXTY_TEAMS = 60;
    private static final int SIX_TURNS = 6;
    private static final double SOME_PROBABILITY = 0.6;

    @Test
    void fewerThanTwoTeamsAreRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CupObjective(1, 1, 1, SOME_PROBABILITY))
                .withMessageContaining("cup team count must be at least 2");
    }

    @Test
    void fewerThanOneTurnIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CupObjective(SIXTY_TEAMS, 0, 1, SOME_PROBABILITY))
                .withMessageContaining("cup turn count must be at least 1");
    }

    @Test
    void aTargetTurnOutsideTheTurnsAndTheWinIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CupObjective(SIXTY_TEAMS, SIX_TURNS, 0, SOME_PROBABILITY))
                .withMessageContaining("cup target turn must be between 1 and 7");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CupObjective(SIXTY_TEAMS, SIX_TURNS, 8, SOME_PROBABILITY))
                .withMessageContaining("cup target turn must be between 1 and 7");
    }

    @Test
    void aProbabilityOutsideZeroExcludedAndOneIncludedIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CupObjective(SIXTY_TEAMS, SIX_TURNS, 2, 0.0))
                .withMessageContaining("cup target reach probability");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CupObjective(SIXTY_TEAMS, SIX_TURNS, 2, 1.001))
                .withMessageContaining("cup target reach probability");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CupObjective(SIXTY_TEAMS, SIX_TURNS, 2, Double.NaN))
                .withMessageContaining("cup target reach probability");
    }

    @Test
    void theBoundsOfTheTeamsTheTurnsTheTargetAndTheProbabilityAreAccepted() {
        CupObjective smallest = new CupObjective(2, 1, 1, 1.0);
        CupObjective winning = new CupObjective(SIXTY_TEAMS, SIX_TURNS, 7, 0.001);

        assertThat(smallest.targetTurn()).isEqualTo(1);
        assertThat(winning.targetTurn()).isEqualTo(7);
    }

    @Test
    void reachingATurnBeforeTheTargetIsBelowTheExpectations() {
        CupObjective objective = new CupObjective(SIXTY_TEAMS, SIX_TURNS, 3, SOME_PROBABILITY);

        assertThat(objective.verdictOf(1)).isEqualTo(ObjectiveVerdict.BELOW);
        assertThat(objective.verdictOf(2)).isEqualTo(ObjectiveVerdict.BELOW);
    }

    @Test
    void reachingTheTargetTurnIsInLineWithTheExpectations() {
        CupObjective objective = new CupObjective(SIXTY_TEAMS, SIX_TURNS, 3, SOME_PROBABILITY);

        assertThat(objective.verdictOf(3)).isEqualTo(ObjectiveVerdict.ON);
    }

    @Test
    void reachingATurnAfterTheTargetIsAboveTheExpectations() {
        CupObjective objective = new CupObjective(SIXTY_TEAMS, SIX_TURNS, 3, SOME_PROBABILITY);

        assertThat(objective.verdictOf(4)).isEqualTo(ObjectiveVerdict.ABOVE);
        assertThat(objective.verdictOf(7)).isEqualTo(ObjectiveVerdict.ABOVE);
    }

    @Test
    void withTheWinAsTargetWinningIsInLineAndLosingTheFinalIsBelow() {
        CupObjective objective = new CupObjective(SIXTY_TEAMS, SIX_TURNS, 7, SOME_PROBABILITY);

        assertThat(objective.isWinTarget()).isTrue();
        assertThat(objective.verdictOf(7)).isEqualTo(ObjectiveVerdict.ON);
        assertThat(objective.verdictOf(6)).isEqualTo(ObjectiveVerdict.BELOW);
    }

    @Test
    void aTargetBeforeTheWinIsNotAWinTarget() {
        CupObjective objective = new CupObjective(SIXTY_TEAMS, SIX_TURNS, 6, SOME_PROBABILITY);

        assertThat(objective.isWinTarget()).isFalse();
    }

    @Test
    void aReachedTurnOutsideTheTurnsAndTheWinIsRejected() {
        CupObjective objective = new CupObjective(SIXTY_TEAMS, SIX_TURNS, 3, SOME_PROBABILITY);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> objective.verdictOf(0))
                .withMessageContaining("cup turn must be between 1 and 7");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> objective.verdictOf(8))
                .withMessageContaining("cup turn must be between 1 and 7");
    }

    @Test
    void theSurvivorsAtTheStartOfTheFirstTurnAreAllTheTeams() {
        CupObjective objective = new CupObjective(SIXTY_TEAMS, SIX_TURNS, 3, SOME_PROBABILITY);

        assertThat(objective.survivorsAtStartOf(1)).isEqualTo(SIXTY_TEAMS);
    }

    @Test
    void theSurvivorsAtTheStartOfTheFullTurnsAreThePowersOfTwoDownToTheFinal() {
        CupObjective objective = new CupObjective(SIXTY_TEAMS, SIX_TURNS, 3, SOME_PROBABILITY);

        assertThat(objective.survivorsAtStartOf(2)).isEqualTo(32);
        assertThat(objective.survivorsAtStartOf(3)).isEqualTo(16);
        assertThat(objective.survivorsAtStartOf(4)).isEqualTo(8);
        assertThat(objective.survivorsAtStartOf(5)).isEqualTo(4);
        assertThat(objective.survivorsAtStartOf(6)).isEqualTo(2);
    }

    @Test
    void theWinOfTheCupHasASingleSurvivor() {
        CupObjective objective = new CupObjective(SIXTY_TEAMS, SIX_TURNS, 3, SOME_PROBABILITY);

        assertThat(objective.survivorsAtStartOf(7)).isEqualTo(1);
    }

    @Test
    void inACupOfTwoTeamsTheFinalStartsWithTwoSurvivorsAndTheWinWithOne() {
        CupObjective objective = new CupObjective(2, 1, 1, 1.0);

        assertThat(objective.survivorsAtStartOf(1)).isEqualTo(2);
        assertThat(objective.survivorsAtStartOf(2)).isEqualTo(1);
    }

    @Test
    void aTurnOutsideTheTurnsAndTheWinHasNoSurvivors() {
        CupObjective objective = new CupObjective(SIXTY_TEAMS, SIX_TURNS, 3, SOME_PROBABILITY);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> objective.survivorsAtStartOf(0))
                .withMessageContaining("cup turn must be between 1 and 7");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> objective.survivorsAtStartOf(8))
                .withMessageContaining("cup turn must be between 1 and 7");
    }
}
