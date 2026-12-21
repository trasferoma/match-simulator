package org.tasktelemetry.matchsimulator.league.lineup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad;

class LineupDeskTest {

    private static final String FOUR_FOUR_TWO = "4-4-2";
    private static final String THREE_FIVE_TWO = "3-5-2";

    private final CoachConfig config = CoachConfig.defaults();
    private final Squad roster = RosterSquads.fullRoster("Alpha");
    private final LineupDesk emptyDesk = LineupDesk.openEmpty(MatchSquad.of(roster), config);

    @Test
    void theDeskOpensEmptyInTheFourFourTwoWithoutASelectionNorANotice() {
        LineupDraft draft = emptyDesk.draft();

        assertThat(draft.letters()).isEmpty();
        assertThat(draft.formation().label()).isEqualTo(FOUR_FOUR_TWO);
        assertThat(emptyDesk.formations().get(emptyDesk.formationIndex()).label()).isEqualTo(FOUR_FOUR_TWO);
        assertThat(requiredCounts(draft)).containsExactly(1, 4, 4, 2, config.maximumBenchSize());
        assertThat(emptyDesk.selectedLetter()).isEmpty();
        assertThat(emptyDesk.notice()).isEqualTo(LineupNotice.NONE);
        assertThat(emptyDesk.completeDraft()).isEmpty();
    }

    @Test
    void theOpeningBenchHasFourReservesTheLimitOfTheConfiguration() {
        assertThat(emptyDesk.draft().requiredOf(LineupLetter.RESERVE)).isEqualTo(4);
        assertThat(config.maximumBenchSize()).isEqualTo(4);
    }

    @Test
    void selectingALetterWithFreePlacesSelectsIt() {
        LineupDesk desk = emptyDesk.selectLetter(LineupLetter.DEFENDER);

        assertThat(desk.selectedLetter()).contains(LineupLetter.DEFENDER);
        assertThat(desk.isSelected(LineupLetter.DEFENDER)).isTrue();
        assertThat(desk.notice()).isEqualTo(LineupNotice.NONE);
    }

    @Test
    void tappingAPlayerAfterSelectingALetterAssignsItAndKeepsTheSelectionWhilePlacesRemain() {
        LineupDesk desk = emptyDesk.selectLetter(LineupLetter.DEFENDER).tapPlayer(indexOf(Role.DEFENDER, 1));

        assertThat(desk.draft().letterOf(playerOf(Role.DEFENDER, 1))).contains(LineupLetter.DEFENDER);
        assertThat(desk.draft().assignedOf(LineupLetter.DEFENDER)).isEqualTo(1);
        assertThat(desk.selectedLetter()).contains(LineupLetter.DEFENDER);
        assertThat(desk.notice()).isEqualTo(LineupNotice.NONE);
    }

    @Test
    void aSingleChoiceOfTheLetterAssignsAllItsPlacesInARow() {
        LineupDesk desk = emptyDesk.selectLetter(LineupLetter.DEFENDER);
        for (int number = 1; number <= 4; number++) {
            desk = desk.tapPlayer(indexOf(Role.DEFENDER, number));
        }

        assertThat(desk.draft().assignedOf(LineupLetter.DEFENDER)).isEqualTo(4);
    }

    @Test
    void theSelectionIsEmptiedWhenTheLastPlaceOfTheLetterIsAssigned() {
        LineupDesk desk = emptyDesk.selectLetter(LineupLetter.DEFENDER);
        for (int number = 1; number <= 3; number++) {
            desk = desk.tapPlayer(indexOf(Role.DEFENDER, number));
        }
        assertThat(desk.selectedLetter()).contains(LineupLetter.DEFENDER);

        LineupDesk lastAssigned = desk.tapPlayer(indexOf(Role.DEFENDER, 4));

        assertThat(lastAssigned.selectedLetter()).isEmpty();
        assertThat(lastAssigned.isSelected(LineupLetter.DEFENDER)).isFalse();
    }

    @Test
    void removingALetterWithAnActiveSelectionDoesNotChangeTheChosenLetter() {
        LineupDesk assigned = emptyDesk.selectLetter(LineupLetter.DEFENDER)
                .tapPlayer(indexOf(Role.DEFENDER, 1))
                .tapPlayer(indexOf(Role.DEFENDER, 2));

        LineupDesk desk = assigned.tapPlayer(indexOf(Role.DEFENDER, 1));

        assertThat(desk.draft().letterOf(playerOf(Role.DEFENDER, 1))).isEmpty();
        assertThat(desk.selectedLetter()).contains(LineupLetter.DEFENDER);
    }

    @Test
    void tappingAPlayerWithoutASelectionAssignsTheLetterOfItsRoleAndKeepsNoSelection() {
        LineupDesk desk = emptyDesk.tapPlayer(indexOf(Role.FORWARD, 1));

        assertThat(desk.draft().letterOf(playerOf(Role.FORWARD, 1))).contains(LineupLetter.FORWARD);
        assertThat(desk.selectedLetter()).isEmpty();
        assertThat(desk.notice()).isEqualTo(LineupNotice.NONE);
    }

    @Test
    void tappingAPlayerWhoseRoleIsFullWithoutASelectionAssignsAReserve() {
        LineupDesk goalkeeperAssigned = emptyDesk.tapPlayer(indexOf(Role.GOALKEEPER, 1));

        LineupDesk desk = goalkeeperAssigned.tapPlayer(indexOf(Role.GOALKEEPER, 2));

        assertThat(desk.draft().letterOf(playerOf(Role.GOALKEEPER, 2))).contains(LineupLetter.RESERVE);
        assertThat(desk.selectedLetter()).isEmpty();
    }

    @Test
    void tappingAPlayerWhenEveryPlaceIsAssignedWarnsThatTheLineupIsFullAndChangesNothing() {
        LineupDesk full = fullDesk();

        LineupDesk desk = full.tapPlayer(indexOf(Role.FORWARD, 4));

        assertThat(desk.notice()).isEqualTo(LineupNotice.LINEUP_FULL);
        assertThat(desk.draft()).isEqualTo(full.draft());
    }

    @Test
    void aSelectedLetterWinsOverTheRoleOfThePlayer() {
        LineupDesk desk = emptyDesk.selectLetter(LineupLetter.MIDFIELDER).tapPlayer(indexOf(Role.FORWARD, 1));

        assertThat(desk.draft().letterOf(playerOf(Role.FORWARD, 1))).contains(LineupLetter.MIDFIELDER);
    }

    @Test
    void tappingAPlayerWithALetterRemovesItAndKeepsTheSelection() {
        int forward = indexOf(Role.FORWARD, 1);
        LineupDesk assigned = emptyDesk.selectLetter(LineupLetter.FORWARD).tapPlayer(forward);

        LineupDesk desk = assigned.selectLetter(LineupLetter.DEFENDER).tapPlayer(forward);

        assertThat(desk.draft().letterOf(playerOf(Role.FORWARD, 1))).isEmpty();
        assertThat(desk.draft().canAssign(LineupLetter.FORWARD)).isTrue();
        assertThat(desk.selectedLetter()).contains(LineupLetter.DEFENDER);
        assertThat(desk.notice()).isEqualTo(LineupNotice.NONE);
    }

    @Test
    void aLetterWhosePlacesAreAllAssignedCannotBeSelectedAndTheSelectionStays() {
        LineupDesk goalkeeperAssigned = emptyDesk.selectLetter(LineupLetter.GOALKEEPER)
                .tapPlayer(indexOf(Role.GOALKEEPER, 1));
        LineupDesk defenderSelected = goalkeeperAssigned.selectLetter(LineupLetter.DEFENDER);

        LineupDesk desk = defenderSelected.selectLetter(LineupLetter.GOALKEEPER);

        assertThat(desk.notice()).isEqualTo(LineupNotice.LETTER_EXHAUSTED);
        assertThat(desk.selectedLetter()).contains(LineupLetter.DEFENDER);
        assertThat(desk.draft().canAssign(LineupLetter.GOALKEEPER)).isFalse();
    }

    @Test
    void aGoalkeeperLetterOnAnOutfielderAndAnOutfieldLetterOnAGoalkeeperAreOutOfPosition() {
        LineupDesk goalkeeperLetterOnADefender = emptyDesk.selectLetter(LineupLetter.GOALKEEPER)
                .tapPlayer(indexOf(Role.DEFENDER, 1));
        LineupDesk defenderLetterOnAGoalkeeper = emptyDesk.selectLetter(LineupLetter.DEFENDER)
                .tapPlayer(indexOf(Role.GOALKEEPER, 1));

        assertThat(goalkeeperLetterOnADefender.draft().isOutOfPosition(playerOf(Role.DEFENDER, 1))).isTrue();
        assertThat(defenderLetterOnAGoalkeeper.draft().isOutOfPosition(playerOf(Role.GOALKEEPER, 1))).isTrue();
    }

    @Test
    void aReserveLetterIsNeverOutOfPosition() {
        LineupDesk desk = emptyDesk.selectLetter(LineupLetter.RESERVE).tapPlayer(indexOf(Role.GOALKEEPER, 2));

        assertThat(desk.draft().letterOf(playerOf(Role.GOALKEEPER, 2))).contains(LineupLetter.RESERVE);
        assertThat(desk.draft().isOutOfPosition(playerOf(Role.GOALKEEPER, 2))).isFalse();
    }

    @Test
    void anUnavailablePlayerIsRefusedWithANoticeAndNothingChanges() {
        Player injured = playerOf(Role.MIDFIELDER, 1);
        LineupDesk desk = deskWithUnavailable(injured).selectLetter(LineupLetter.MIDFIELDER);

        LineupDesk tapped = desk.tapPlayer(indexOf(Role.MIDFIELDER, 1));

        assertThat(tapped.notice()).isEqualTo(LineupNotice.PLAYER_UNAVAILABLE);
        assertThat(tapped.draft()).isEqualTo(desk.draft());
        assertThat(tapped.selectedLetter()).contains(LineupLetter.MIDFIELDER);
        assertThat(tapped.isUnavailable(injured)).isTrue();
    }

    @Test
    void changingTheFormationKeepsTheLettersEmptiesTheSelectionAndShowsTheSurplus() {
        LineupDesk withLetters = assignLetters(emptyDesk, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        withLetters = assignLetters(withLetters, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        LineupDesk selecting = withLetters.selectLetter(LineupLetter.FORWARD);

        LineupDesk desk = selecting.chooseFormation(indexOfFormation(THREE_FIVE_TWO));

        LineupDraft draft = desk.draft();
        assertThat(draft.formation().label()).isEqualTo(THREE_FIVE_TWO);
        assertThat(desk.formationIndex()).isEqualTo(indexOfFormation(THREE_FIVE_TWO));
        assertThat(draft.assignedOf(LineupLetter.DEFENDER)).isEqualTo(4);
        assertThat(draft.requiredOf(LineupLetter.DEFENDER)).isEqualTo(3);
        assertThat(draft.surplusOf(LineupLetter.DEFENDER)).isEqualTo(1);
        assertThat(draft.canAssign(LineupLetter.DEFENDER)).isFalse();
        assertThat(draft.assignedOf(LineupLetter.MIDFIELDER)).isEqualTo(4);
        assertThat(draft.requiredOf(LineupLetter.MIDFIELDER)).isEqualTo(5);
        assertThat(draft.canAssign(LineupLetter.MIDFIELDER)).isTrue();
        assertThat(desk.selectedLetter()).isEmpty();
        assertThat(desk.notice()).isEqualTo(LineupNotice.NONE);
        assertThat(selecting.selectedLetter()).contains(LineupLetter.FORWARD);
    }

    @Test
    void theConfirmationIsRefusedUntilTheDraftIsCompleteThenAccepted() {
        LineupDesk desk = assignLetters(emptyDesk, Role.GOALKEEPER, 1, LineupLetter.GOALKEEPER);
        desk = assignLetters(desk, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        desk = assignLetters(desk, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        assertThat(desk.completeDraft()).isEmpty();

        desk = assignLetters(desk, Role.FORWARD, 2, LineupLetter.FORWARD);
        assertThat(desk.completeDraft()).isEmpty();
        LineupDesk threeReserves = assignReserves(desk, 3);
        assertThat(threeReserves.completeDraft()).isEmpty();

        LineupDesk complete = assignReserves(desk, 4);

        assertThat(complete.completeDraft()).contains(complete.draft());
        assertThat(complete.completeDraft().orElseThrow().isComplete()).isTrue();
    }

    @Test
    void aRememberedDraftWithFewerReservesIsOpenedWithItsLettersAndFreePlacesAndCannotBeConfirmed() {
        LineupDraft oneReserveShort = completeDraft().withoutLetter(playerOf(Role.DEFENDER, 5));

        LineupDesk desk = LineupDesk.open(MatchSquad.of(roster), oneReserveShort, config);

        assertThat(desk.draft()).isEqualTo(oneReserveShort);
        assertThat(desk.draft().canAssign(LineupLetter.RESERVE)).isTrue();
        assertThat(desk.completeDraft()).isEmpty();
    }

    @Test
    void aSquadWithAShortBenchAsksOnlyForTheReservesItCanSupply() {
        List<Player> thirteen = roster.players().subList(0, Team.STARTERS_COUNT + 2);
        Squad shortBench = new Squad(roster.name(), roster.coach(), thirteen);

        LineupDesk desk = LineupDesk.openEmpty(MatchSquad.of(shortBench), config);

        assertThat(desk.draft().requiredOf(LineupLetter.RESERVE)).isEqualTo(2);
    }

    @Test
    void aRememberedDraftIsOpenedWithItsLetters() {
        LineupDraft remembered = completeDraft();

        LineupDesk desk = LineupDesk.open(MatchSquad.of(roster), remembered, config);

        assertThat(desk.draft()).isEqualTo(remembered);
        assertThat(desk.completeDraft()).isPresent();
        assertThat(desk.selectedLetter()).isEmpty();
        assertThat(desk.notice()).isEqualTo(LineupNotice.NONE);
    }

    @Test
    void aRememberedDraftLosesTheLetterOfAPlayerNowUnavailableAndTheButtonIsEnabledAgain() {
        LineupDraft remembered = completeDraft();
        Player starterDefender = playerOf(Role.DEFENDER, 1);
        MatchSquad matchSquad = new MatchSquad(roster, List.of(starterDefender), List.of());

        LineupDesk desk = LineupDesk.open(matchSquad, remembered, config);

        assertThat(desk.draft().letterOf(starterDefender)).isEmpty();
        assertThat(desk.draft().assignedOf(LineupLetter.DEFENDER)).isEqualTo(3);
        assertThat(desk.draft().canAssign(LineupLetter.DEFENDER)).isTrue();
        assertThat(desk.completeDraft()).isEmpty();
        assertThat(desk.tapPlayer(indexOf(Role.DEFENDER, 1)).notice()).isEqualTo(LineupNotice.PLAYER_UNAVAILABLE);
    }

    @Test
    void aRememberedDraftLosesTheLettersOfPlayersWhoAreNotInTheMatchSquad() {
        LineupDraft remembered = completeDraft();
        Player leftOut = playerOf(Role.FORWARD, 1);
        List<Player> withoutLeftOut = roster.players().stream()
                .filter(player -> !player.equals(leftOut))
                .toList();
        Squad squadWithoutLeftOut = new Squad(roster.name(), roster.coach(), withoutLeftOut);

        LineupDesk desk = LineupDesk.open(MatchSquad.of(squadWithoutLeftOut), remembered, config);

        assertThat(desk.draft().letterOf(leftOut)).isEmpty();
        assertThat(desk.draft().letters()).hasSize(remembered.letters().size() - 1);
    }

    @Test
    void theDeskOfAFriendlyHasNoUnavailablePlayersAndNoYouth() {
        for (int index = 0; index < roster.players().size(); index++) {
            Player player = emptyDesk.playerAt(index);
            assertThat(emptyDesk.isUnavailable(player)).isFalse();
            assertThat(emptyDesk.isYouth(player)).isFalse();
        }
    }

    @Test
    void aYouthPlayerAfterTheRosterCanReceiveALetter() {
        Player youth = RosterSquads.outsider("Primavera 9.1", Role.DEFENDER);
        Squad squadWithYouth = RosterSquads.withPlayers(roster, youth);
        MatchSquad matchSquad = new MatchSquad(squadWithYouth, List.of(), List.of(youth));
        int youthIndex = roster.players().size();

        LineupDesk desk = LineupDesk.openEmpty(matchSquad, config)
                .selectLetter(LineupLetter.DEFENDER)
                .tapPlayer(youthIndex);

        assertThat(desk.isYouth(desk.playerAt(youthIndex))).isTrue();
        assertThat(desk.draft().letterOf(youth)).contains(LineupLetter.DEFENDER);
    }

    @Test
    void everyCommandReturnsANewDeskAndLeavesTheOldOneUnchanged() {
        LineupDesk selected = emptyDesk.selectLetter(LineupLetter.FORWARD);

        LineupDesk assigned = selected.tapPlayer(indexOf(Role.FORWARD, 1));

        assertThat(assigned).isNotSameAs(selected);
        assertThat(selected.draft().letters()).isEmpty();
        assertThat(selected.selectedLetter()).contains(LineupLetter.FORWARD);
        assertThat(emptyDesk.selectedLetter()).isEmpty();
    }

    @Test
    void anIndexOutsideTheSquadOrTheCatalogIsRejected() {
        int playerCount = roster.players().size();
        int formationCount = emptyDesk.formations().size();

        assertThatIllegalArgumentException().isThrownBy(() -> emptyDesk.tapPlayer(-1))
                .withMessageContaining("-1");
        assertThatIllegalArgumentException().isThrownBy(() -> emptyDesk.tapPlayer(playerCount))
                .withMessageContaining(String.valueOf(playerCount));
        assertThatIllegalArgumentException().isThrownBy(() -> emptyDesk.chooseFormation(-1));
        assertThatIllegalArgumentException().isThrownBy(() -> emptyDesk.chooseFormation(formationCount));
    }

    @Test
    void nullArgumentsAreRejected() {
        MatchSquad matchSquad = MatchSquad.of(roster);
        LineupDraft draft = emptyDesk.draft();

        assertThatNullPointerException().isThrownBy(() -> LineupDesk.openEmpty(null, config))
                .withMessageContaining("match squad");
        assertThatNullPointerException().isThrownBy(() -> LineupDesk.openEmpty(matchSquad, null))
                .withMessageContaining("configuration");
        assertThatNullPointerException().isThrownBy(() -> LineupDesk.open(null, draft, config))
                .withMessageContaining("match squad");
        assertThatNullPointerException().isThrownBy(() -> LineupDesk.open(matchSquad, null, config))
                .withMessageContaining("remembered");
        assertThatNullPointerException().isThrownBy(() -> LineupDesk.open(matchSquad, draft, null))
                .withMessageContaining("configuration");
        assertThatNullPointerException().isThrownBy(() -> emptyDesk.selectLetter(null))
                .withMessageContaining("letter");
    }

    private LineupDesk deskWithUnavailable(Player unavailable) {
        MatchSquad matchSquad = new MatchSquad(roster, List.of(unavailable), List.of());
        return LineupDesk.openEmpty(matchSquad, config);
    }

    private LineupDesk assignLetters(LineupDesk desk, Role role, int count, LineupLetter letter) {
        LineupDesk updated = desk;
        for (int number = 1; number <= count; number++) {
            updated = updated.selectLetter(letter).tapPlayer(indexOf(role, number));
        }
        return updated;
    }

    private LineupDraft completeDraft() {
        return fullDesk().completeDraft().orElseThrow();
    }

    private LineupDesk fullDesk() {
        LineupDesk desk = assignLetters(emptyDesk, Role.GOALKEEPER, 1, LineupLetter.GOALKEEPER);
        desk = assignLetters(desk, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        desk = assignLetters(desk, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        desk = assignLetters(desk, Role.FORWARD, 2, LineupLetter.FORWARD);
        return assignReserves(desk, config.maximumBenchSize());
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

    private Player playerOf(Role role, int number) {
        return RosterSquads.player(roster, role, number);
    }

    private int indexOf(Role role, int number) {
        Player player = playerOf(role, number);
        return roster.players().indexOf(player);
    }

    private int indexOfFormation(String label) {
        List<Formation> formations = emptyDesk.formations();
        for (int index = 0; index < formations.size(); index++) {
            if (formations.get(index).label().equals(label)) {
                return index;
            }
        }
        throw new IllegalStateException("no formation " + label);
    }

    private static List<Integer> requiredCounts(LineupDraft draft) {
        return List.of(
                draft.requiredOf(LineupLetter.GOALKEEPER),
                draft.requiredOf(LineupLetter.DEFENDER),
                draft.requiredOf(LineupLetter.MIDFIELDER),
                draft.requiredOf(LineupLetter.FORWARD),
                draft.requiredOf(LineupLetter.RESERVE));
    }
}
