package org.tasktelemetry.matchsimulator.coach.lineup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class LineupChoiceStrengthFactorTest {

    private static final double FACTOR = 1.05;

    private final LineupChoice choice = new LineupChoice(CoachConfig.defaults());
    private final Squad opponent = TestSquads.fullSquad("B", 55);

    @Test
    void aFreeSelectionLeavesTheTeamAtTheNeutralFactor() {
        Squad own = TestSquads.fullSquad("A", 60);

        PreMatchDecision decision = choice.decide(own, opponent, MatchSide.HOME, SideSelection.free());

        assertThat(decision.team().strengthFactor()).isEqualTo(Team.NEUTRAL_STRENGTH_FACTOR);
    }

    @Test
    void theTeamWithNaturalStartersCarriesTheFactorOfTheSelection() {
        Squad own = TestSquads.fullSquad("A", 60);
        SideSelection selection = SideSelection.free().withStrengthFactor(FACTOR);

        PreMatchDecision decision = choice.decide(own, opponent, MatchSide.HOME, selection);

        assertThat(decision.team().strengthFactor()).isEqualTo(FACTOR);
    }

    @Test
    void theTeamWithOutOfPositionStartersCarriesTheFactorOfTheSelection() {
        Squad own = TestSquads.uniformSquad("A", 1, 2, 7, 1, 50);
        SideSelection selection = SideSelection.free().withStrengthFactor(FACTOR);

        PreMatchDecision decision = choice.decide(own, opponent, MatchSide.HOME, selection);

        assertThat(decision.team().startingSectors()).isNotEmpty();
        assertThat(decision.team().strengthFactor()).isEqualTo(FACTOR);
    }

    @Test
    void theTeamFromTheLineupChosenByTheUserCarriesTheFactorOfTheSelection() {
        Squad own = TestSquads.fullSquad("A", 60);
        LineupDraft draft = TestDrafts.naturalDraft(own.players(), new Formation(4, 4, 2, 0));
        SideSelection selection = SideSelection.chosen(List.of(), draft).withStrengthFactor(FACTOR);

        PreMatchDecision decision = choice.decide(own, opponent, MatchSide.HOME, selection);

        assertThat(decision.team().strengthFactor()).isEqualTo(FACTOR);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY})
    void aNonPositiveOrNonFiniteFactorIsRejected(double factor) {
        SideSelection selection = SideSelection.free();

        assertThatThrownBy(() -> selection.withStrengthFactor(factor))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
