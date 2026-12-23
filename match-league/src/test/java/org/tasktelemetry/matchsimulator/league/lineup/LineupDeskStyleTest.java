package org.tasktelemetry.matchsimulator.league.lineup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad;

class LineupDeskStyleTest {

    private static final int AUTOMATIC_INDEX = 0;
    private static final List<PlayStyle> ORDINARY_STYLES = Arrays.stream(PlayStyle.values())
            .filter(style -> !style.isSituational())
            .toList();
    private static final int LAST_STYLE_INDEX = ORDINARY_STYLES.size();

    private final CoachConfig config = CoachConfig.defaults();
    private final Squad roster = RosterSquads.fullRoster("Alpha");
    private final MatchSquad matchSquad = MatchSquad.of(roster);
    private final LineupDesk emptyDesk = LineupDesk.openEmpty(matchSquad, config);

    @Test
    void theOptionsAreAutomaticFollowedByTheOrdinaryStylesInTheOrderOfTheEnum() {
        List<Optional<PlayStyle>> options = emptyDesk.styleOptions();

        assertThat(options).hasSize(ORDINARY_STYLES.size() + 1);
        assertThat(options.get(AUTOMATIC_INDEX)).isEmpty();
        List<PlayStyle> styles = options.stream()
                .skip(1)
                .map(Optional::orElseThrow)
                .toList();
        assertThat(styles).containsExactlyElementsOf(ORDINARY_STYLES);
    }

    @Test
    void theDeskOpensEmptyOnAutomatic() {
        assertThat(emptyDesk.styleIndex()).isEqualTo(AUTOMATIC_INDEX);
        assertThat(emptyDesk.draft().style()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = PlayStyle.class, names = "PRECAUTION", mode = Mode.EXCLUDE)
    void theDeskOpensOnTheRememberedStyle(PlayStyle remembered) {
        LineupDraft draft = LineupDraft.empty(emptyDesk.draft().formation(), 4).withStyle(remembered);

        LineupDesk desk = LineupDesk.open(matchSquad, draft, config);

        assertThat(desk.draft().style()).contains(remembered);
        assertThat(desk.styleOptions().get(desk.styleIndex())).contains(remembered);
    }

    @ParameterizedTest
    @EnumSource(value = PlayStyle.class, names = "PRECAUTION", mode = Mode.EXCLUDE)
    void choosingAStyleSetsItOnTheDraftAndMovesTheIndex(PlayStyle chosen) {
        int index = emptyDesk.styleOptions().indexOf(Optional.of(chosen));

        LineupDesk desk = emptyDesk.chooseStyle(index);

        assertThat(desk.draft().style()).contains(chosen);
        assertThat(desk.styleIndex()).isEqualTo(index);
    }

    @Test
    void choosingAutomaticAfterAStyleClearsTheStyle() {
        LineupDesk withStyle = emptyDesk.chooseStyle(LAST_STYLE_INDEX);

        LineupDesk desk = withStyle.chooseStyle(AUTOMATIC_INDEX);

        assertThat(withStyle.draft().style()).isPresent();
        assertThat(desk.draft().style()).isEmpty();
        assertThat(desk.styleIndex()).isEqualTo(AUTOMATIC_INDEX);
    }

    @Test
    void changingTheStyleKeepsTheLettersTheFormationAndTheSelectedLetter() {
        Player defender = RosterSquads.player(roster, Role.DEFENDER, 1);
        int defenderIndex = roster.players().indexOf(defender);
        LineupDesk lettered = emptyDesk.selectLetter(LineupLetter.DEFENDER).tapPlayer(defenderIndex);
        LineupDesk otherFormation = lettered.chooseFormation(0).selectLetter(LineupLetter.MIDFIELDER);

        LineupDesk desk = otherFormation.chooseStyle(LAST_STYLE_INDEX);

        assertThat(desk.draft().letters()).isEqualTo(otherFormation.draft().letters());
        assertThat(desk.draft().formation()).isEqualTo(otherFormation.draft().formation());
        assertThat(desk.formationIndex()).isEqualTo(otherFormation.formationIndex());
        assertThat(desk.selectedLetter()).contains(LineupLetter.MIDFIELDER);
    }

    @Test
    void theChosenStyleSurvivesFormationChangesLetterAssignmentsAndRemovalsAndReopening() {
        Player defender = RosterSquads.player(roster, Role.DEFENDER, 1);
        int defenderIndex = roster.players().indexOf(defender);
        PlayStyle lastStyle = lastStyle();
        LineupDesk styled = emptyDesk.chooseStyle(LAST_STYLE_INDEX);

        LineupDesk otherFormation = styled.chooseFormation(0);
        LineupDesk assigned = otherFormation.selectLetter(LineupLetter.DEFENDER).tapPlayer(defenderIndex);
        LineupDesk removed = assigned.tapPlayer(defenderIndex);
        LineupDesk reopened = LineupDesk.open(matchSquad, assigned.draft(), config);

        assertThat(otherFormation.draft().style()).contains(lastStyle);
        assertThat(assigned.draft().style()).contains(lastStyle);
        assertThat(removed.draft().style()).contains(lastStyle);
        assertThat(reopened.draft().style()).contains(lastStyle);
    }

    @Test
    void changingTheStyleClearsTheNotice() {
        Player injured = RosterSquads.player(roster, Role.FORWARD, 1);
        LineupDesk deskWithInjured = LineupDesk.openEmpty(new MatchSquad(roster, List.of(injured), List.of()), config);
        LineupDesk withNotice = deskWithInjured.tapPlayer(roster.players().indexOf(injured));

        LineupDesk desk = withNotice.chooseStyle(LAST_STYLE_INDEX);

        assertThat(withNotice.notice()).isEqualTo(LineupNotice.PLAYER_UNAVAILABLE);
        assertThat(desk.notice()).isEqualTo(LineupNotice.NONE);
    }

    @Test
    void anIndexOutsideTheCatalogIsRejectedWithTheAllowedIndexes() {
        assertThatIllegalArgumentException().isThrownBy(() -> emptyDesk.chooseStyle(-1))
                .withMessageContaining("between 0 and " + LAST_STYLE_INDEX)
                .withMessageContaining("was -1");
        assertThatIllegalArgumentException().isThrownBy(() -> emptyDesk.chooseStyle(LAST_STYLE_INDEX + 1))
                .withMessageContaining("between 0 and " + LAST_STYLE_INDEX)
                .withMessageContaining("was " + (LAST_STYLE_INDEX + 1));
    }

    @Test
    void theCompletedDraftCarriesTheChosenStyle() {
        LineupDesk complete = completeDesk();

        Optional<LineupDraft> automatic = complete.completeDraft();
        Optional<LineupDraft> styled = complete.chooseStyle(LAST_STYLE_INDEX).completeDraft();

        assertThat(automatic.orElseThrow().style()).isEmpty();
        PlayStyle lastStyle = lastStyle();
        assertThat(styled.orElseThrow().style()).contains(lastStyle);
    }

    @Test
    void theStyleDoesNotChangeWhetherTheDraftIsComplete() {
        assertThat(emptyDesk.chooseStyle(LAST_STYLE_INDEX).completeDraft()).isEmpty();
        assertThat(completeDesk().chooseStyle(AUTOMATIC_INDEX).completeDraft()).isPresent();
    }

    private PlayStyle lastStyle() {
        return ORDINARY_STYLES.get(ORDINARY_STYLES.size() - 1);
    }

    private LineupDesk completeDesk() {
        LineupDesk desk = assignLetters(emptyDesk, Role.GOALKEEPER, 1, LineupLetter.GOALKEEPER);
        desk = assignLetters(desk, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        desk = assignLetters(desk, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        desk = assignLetters(desk, Role.FORWARD, 2, LineupLetter.FORWARD);
        return assignReserves(desk, config.maximumBenchSize());
    }

    private LineupDesk assignLetters(LineupDesk desk, Role role, int count, LineupLetter letter) {
        LineupDesk updated = desk;
        for (int number = 1; number <= count; number++) {
            Player player = RosterSquads.player(roster, role, number);
            updated = updated.selectLetter(letter).tapPlayer(roster.players().indexOf(player));
        }
        return updated;
    }

    private LineupDesk assignReserves(LineupDesk desk, int count) {
        LineupDesk updated = desk;
        int assigned = 0;
        for (int index = 0; index < roster.players().size() && assigned < count; index++) {
            Player player = updated.playerAt(index);
            if (updated.draft().letterOf(player).isEmpty()) {
                updated = updated.selectLetter(LineupLetter.RESERVE).tapPlayer(index);
                assigned++;
            }
        }
        return updated;
    }
}
