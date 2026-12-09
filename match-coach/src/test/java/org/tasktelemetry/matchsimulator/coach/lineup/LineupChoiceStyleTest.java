package org.tasktelemetry.matchsimulator.coach.lineup;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.coach.config.AssessmentBand;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

class LineupChoiceStyleTest {

    private final LineupChoice choice = new LineupChoice(CoachConfig.defaults());
    private final Squad own = TestSquads.fullSquad("A", 50);
    private final Squad opponent = TestSquads.fullSquad("B", 53);

    private PreMatchDecision decideWith(LineupDraft draft) {
        SideSelection selection = SideSelection.chosen(List.of(), draft);
        return choice.decide(own, opponent, MatchSide.HOME, selection);
    }

    private LineupDraft naturalDraft(Formation formation) {
        return TestDrafts.naturalDraft(own.players(), formation);
    }

    @ParameterizedTest
    @EnumSource(PlayStyle.class)
    void anExplicitStyleIsFieldedWhateverTheBandWouldChoose(PlayStyle chosen) {
        Formation fourFourTwo = new Formation(4, 4, 2, 0);
        LineupDraft draft = naturalDraft(fourFourTwo).withStyle(chosen);

        PreMatchDecision decision = decideWith(draft);

        assertThat(decision.band()).isEqualTo(AssessmentBand.EVEN);
        assertThat(decision.team().style()).isEqualTo(chosen);
    }

    @Test
    void anExplicitStyleIsNotCorrectedWhenTheFormationIsMoreOffensiveThanTheBand() {
        Formation threeFiveTwo = new Formation(3, 5, 2, 1);
        LineupDraft draft = naturalDraft(threeFiveTwo).withStyle(PlayStyle.ATTACKING);

        PreMatchDecision decision = decideWith(draft);

        assertThat(decision.team().style()).isEqualTo(PlayStyle.ATTACKING);
    }

    @Test
    void anExplicitBalancedStyleSurvivesTheForcedDefensiveRule() {
        Formation threeFiveTwo = new Formation(3, 5, 2, 1);
        LineupDraft automatic = naturalDraft(threeFiveTwo);
        LineupDraft balanced = automatic.withStyle(PlayStyle.BALANCED);

        PlayStyle automaticStyle = decideWith(automatic).team().style();
        PlayStyle explicitStyle = decideWith(balanced).team().style();

        assertThat(automaticStyle).isEqualTo(PlayStyle.DEFENSIVE);
        assertThat(explicitStyle).isEqualTo(PlayStyle.BALANCED);
    }

    @Test
    void anAbsentStyleKeepsTheBandStyle() {
        Formation fourFourTwo = new Formation(4, 4, 2, 0);
        LineupDraft draft = naturalDraft(fourFourTwo);

        PreMatchDecision decision = decideWith(draft);

        assertThat(decision.team().style()).isEqualTo(PlayStyle.BALANCED);
    }

    @Test
    void anAbsentStyleKeepsTheForcedDefensiveRuleOfTheMoreOffensiveFormation() {
        Formation threeFiveTwo = new Formation(3, 5, 2, 1);
        LineupDraft draft = naturalDraft(threeFiveTwo);

        PreMatchDecision decision = decideWith(draft);

        assertThat(decision.team().style()).isEqualTo(PlayStyle.DEFENSIVE);
    }

    @Test
    void clearingTheStyleRestoresTheAutomaticChoice() {
        Formation threeFiveTwo = new Formation(3, 5, 2, 1);
        LineupDraft cleared = naturalDraft(threeFiveTwo)
                .withStyle(PlayStyle.ATTACKING)
                .withAutomaticStyle();

        PreMatchDecision decision = decideWith(cleared);

        assertThat(decision.team().style()).isEqualTo(PlayStyle.DEFENSIVE);
    }
}
