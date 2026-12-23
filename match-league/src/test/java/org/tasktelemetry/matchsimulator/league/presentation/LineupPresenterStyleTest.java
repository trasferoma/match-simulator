package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad;
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk;

class LineupPresenterStyleTest {

    private static final int LAST_STYLE_INDEX = (int) Arrays.stream(PlayStyle.values())
            .filter(style -> !style.isSituational())
            .count();

    private final LineupPresenter presenter = LeaguePresenter.italian().lineupPresenter();
    private final CoachConfig config = CoachConfig.defaults();
    private final Squad roster = RosterSquads.fullRoster("Alpha");
    private final LineupDesk emptyDesk = LineupDesk.openEmpty(MatchSquad.of(roster), config);

    @Test
    void theViewOffersAutomaticAndTheFiveStylesWithTheirItalianLabelsCapitalized() {
        LineupView view = presenter.view(emptyDesk);

        assertThat(view.styles()).extracting(StyleOptionView::label)
                .containsExactly("Automatico", "Equilibrato", "Offensivo", "Difensivo", "Di possesso",
                        "Di contropiede");
        assertThat(view.styles()).extracting(StyleOptionView::index).containsExactly(0, 1, 2, 3, 4, 5);
    }

    @Test
    void theEmptyDeskHasAutomaticSelected() {
        LineupView view = presenter.view(emptyDesk);

        assertThat(view.styles()).extracting(StyleOptionView::selected)
                .containsExactly(true, false, false, false, false, false);
    }

    @Test
    void theChosenStyleIsTheOnlySelectedOne() {
        LineupView view = presenter.view(emptyDesk.chooseStyle(LAST_STYLE_INDEX));

        assertThat(view.styles()).extracting(StyleOptionView::selected)
                .containsExactly(false, false, false, false, false, true);
    }

    @Test
    void theConfirmationDoesNotDependOnTheStyle() {
        LineupView automatic = presenter.view(emptyDesk);
        LineupView styled = presenter.view(emptyDesk.chooseStyle(LAST_STYLE_INDEX));

        assertThat(automatic.confirmEnabled()).isFalse();
        assertThat(styled.confirmEnabled()).isEqualTo(automatic.confirmEnabled());
    }

    @Test
    void changingTheStyleLeavesTheLettersAndTheNoticeOfTheViewUntouched() {
        Player defender = RosterSquads.player(roster, Role.DEFENDER, 1);
        int defenderIndex = roster.players().indexOf(defender);
        LineupDesk lettered = emptyDesk.selectLetter(LineupLetter.DEFENDER).tapPlayer(defenderIndex);

        LineupView before = presenter.view(lettered);
        LineupView after = presenter.view(lettered.chooseStyle(LAST_STYLE_INDEX));

        assertThat(after.buttons()).isEqualTo(before.buttons());
        assertThat(after.groups()).isEqualTo(before.groups());
        assertThat(after.formations()).isEqualTo(before.formations());
        assertThat(after.notice()).isEqualTo(before.notice());
    }
}
