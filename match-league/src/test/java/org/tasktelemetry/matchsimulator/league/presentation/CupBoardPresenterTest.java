package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class CupBoardPresenterTest {

    private static final String USER = "t15";
    private static final String EMPTY = "empty";

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final CupBoardPresenter presenter = CupBoardPresenter.standard(messages);

    @Test
    void aCupWithoutScheduleHasNoBoard() {
        assertThat(presenter.boardOf(Cup.none(), USER)).isEmpty();
    }

    @Test
    void theBoardRejectsANullCupAndANullUserTeam() {
        assertThatNullPointerException().isThrownBy(() -> presenter.boardOf(null, USER));
        assertThatNullPointerException().isThrownBy(() -> presenter.boardOf(Cup.none(), null));
    }

    @Test
    void theBoardHasItsTitles() {
        Cup cup = sixteenTeamCupWithClosedTurns(0);

        CupBoardView board = boardOf(cup);

        assertThat(board.title()).isEqualTo("Coppa");
        assertThat(board.turnsTitle()).isEqualTo("Turni");
        assertThat(board.bracketTitle()).isEqualTo("Tabellone");
    }

    @Test
    void aCupOfSixteenIsATableUntilTheRoundOfSixteenIsClosed() {
        CupBoardView beforeAnyTurn = boardOf(sixteenTeamCupWithClosedTurns(0));
        CupBoardView afterTheRoundOfSixteen = boardOf(sixteenTeamCupWithClosedTurns(1));

        assertThat(beforeAnyTurn.mode()).isEqualTo(CupViewMode.TABLE);
        assertThat(beforeAnyTurn.bracketColumns()).isEmpty();
        assertThat(afterTheRoundOfSixteen.mode()).isEqualTo(CupViewMode.BRACKET);
    }

    @Test
    void aPreliminaryTurnWithByesLeavesTheCupATableWithTheByesListed() {
        CupBoardView board = boardOf(twentyTeamCupWithClosedTurns(1));

        CupTurnView preliminary = board.turns().getFirst();
        assertThat(board.mode()).isEqualTo(CupViewMode.TABLE);
        assertThat(board.bracketColumns()).isEmpty();
        assertThat(preliminary.name()).isEqualTo("Turno preliminare");
        assertThat(preliminary.ties()).hasSize(4);
        assertThat(preliminary.byesLabel()).isEqualTo("A riposo:");
        assertThat(preliminary.byeTeams())
                .containsExactly("t09", "t10", "t11", "t12", "t13", "t14", "t15", "t16", "t17", "t18", "t19", "t20");
    }

    @Test
    void aCupWithAPreliminaryTurnBecomesABracketFromItsRoundOfSixteenAndKeepsEveryTurnInTheTable() {
        CupBoardView board = boardOf(twentyTeamCupWithClosedTurns(2));

        assertThat(board.mode()).isEqualTo(CupViewMode.BRACKET);
        assertThat(board.turns()).extracting(CupTurnView::name)
                .containsExactly("Turno preliminare", "Ottavi di finale");
        assertThat(labelsOf(board.bracketColumns().getFirst())).hasSize(8).doesNotContain(EMPTY);
    }

    @Test
    void aTurnWithoutByesHasAnEmptyByesLabelAndNoByeTeams() {
        CupBoardView board = boardOf(sixteenTeamCupWithClosedTurns(1));

        CupTurnView turn = board.turns().getFirst();
        assertThat(turn.byesLabel()).isEmpty();
        assertThat(turn.byeTeams()).isEmpty();
    }

    @Test
    void theTableListsEveryClosedTurnInOrderWithItsTiesAndTheirResults() {
        CupBoardView board = boardOf(sixteenTeamCupWithClosedTurns(2));

        assertThat(board.turns()).extracting(CupTurnView::name)
                .containsExactly("Ottavi di finale", "Quarti di finale");
        CupTieView firstTie = board.turns().getFirst().ties().getFirst();
        assertThat(firstTie.homeTeam()).isEqualTo("t01");
        assertThat(firstTie.awayTeam()).isEqualTo("t02");
        assertThat(firstTie.homeGoals()).isEqualTo(1);
        assertThat(firstTie.awayGoals()).isZero();
        assertThat(firstTie.winner()).isEqualTo("t01");
        assertThat(firstTie.shootoutLine()).isEmpty();
    }

    @Test
    void aTieDecidedByPenaltiesShowsTheShootout() {
        CupTie tie = new CupTie("t01", "t02", 1, 1, 4, 3, "t01", CupDecision.PENALTIES);
        CupTurnResult finalTurn = new CupTurnResult(1, List.of(tie), List.of());
        CupSchedule schedule = CupSchedule.spreadOver(2, 2);
        Cup cup = Cup.scheduled(schedule).withClosedTurn(finalTurn);

        CupTieView view = boardOf(cup).turns().getFirst().ties().getFirst();

        assertThat(view.homeGoals()).isEqualTo(1);
        assertThat(view.awayGoals()).isEqualTo(1);
        assertThat(view.shootoutLine()).isEqualTo("dopo i rigori 4-3");
        assertThat(view.winner()).isEqualTo("t01");
    }

    @Test
    void theBracketIsBuiltBackwardsFromTheMostAdvancedTurnSoThatTheFeedersOfEveryTieAreAdjacent() {
        CupBoardView board = boardOf(sixteenTeamCupWithClosedTurns(4));

        List<CupBracketColumnView> columns = board.bracketColumns();
        assertThat(labelsOf(columns.get(0))).containsExactly(
                "t01-t02", "t15-t16", "t11-t12", "t05-t06", "t07-t08", "t13-t14", "t09-t10", "t03-t04");
        assertThat(labelsOf(columns.get(1))).containsExactly("t01-t15", "t11-t05", "t07-t13", "t09-t03");
        assertThat(labelsOf(columns.get(2))).containsExactly("t01-t11", "t07-t09");
        assertThat(labelsOf(columns.get(3))).containsExactly("t01-t07");
    }

    @Test
    void everyTieOfTheBracketIsFedByTheTwoAdjacentTiesOfThePreviousColumn() {
        CupBoardView board = boardOf(sixteenTeamCupWithClosedTurns(4));

        List<CupBracketColumnView> columns = board.bracketColumns();
        for (int column = 1; column < columns.size(); column++) {
            assertEveryTieIsFedByTheAdjacentPair(columns.get(column - 1), columns.get(column));
        }
    }

    @Test
    void theBracketHasEightFourTwoAndOneSlotsWithTheNameOfTheirTurn() {
        CupBoardView board = boardOf(sixteenTeamCupWithClosedTurns(1));

        assertThat(board.bracketColumns()).extracting(CupBracketColumnView::name)
                .containsExactly("Ottavi di finale", "Quarti di finale", "Semifinali", "Finale");
        assertThat(board.bracketColumns()).extracting(column -> column.slots().size())
                .containsExactly(8, 4, 2, 1);
    }

    @Test
    void theTurnsNotYetPlayedAreEmptySlotsAndTheTurnsPlayedAreNot() {
        CupBoardView board = boardOf(sixteenTeamCupWithClosedTurns(2));

        List<CupBracketColumnView> columns = board.bracketColumns();
        assertThat(labelsOf(columns.get(0))).doesNotContain(EMPTY).hasSize(8);
        assertThat(labelsOf(columns.get(1))).doesNotContain(EMPTY).hasSize(4);
        assertThat(labelsOf(columns.get(2))).containsExactly(EMPTY, EMPTY);
        assertThat(labelsOf(columns.get(3))).containsExactly(EMPTY);
    }

    @Test
    void whenOnlyTheRoundOfSixteenIsClosedItsTiesKeepTheDrawOrderAndTheRestIsEmpty() {
        CupBoardView board = boardOf(sixteenTeamCupWithClosedTurns(1));

        List<CupBracketColumnView> columns = board.bracketColumns();
        assertThat(labelsOf(columns.get(0))).containsExactly(
                "t01-t02", "t03-t04", "t05-t06", "t07-t08", "t09-t10", "t11-t12", "t13-t14", "t15-t16");
        assertThat(labelsOf(columns.get(1))).containsOnly(EMPTY);
    }

    @Test
    void theBracketOnlyContainsTiesOfClosedTurns() {
        CupBoardView board = boardOf(sixteenTeamCupWithClosedTurns(3));

        long playedSlots = board.bracketColumns().stream()
                .flatMap(column -> column.slots().stream())
                .filter(slot -> slot instanceof CupBracketSlotView.Played)
                .count();

        assertThat(playedSlots).isEqualTo(8 + 4 + 2);
    }

    @Test
    void theTiesOfTheUserTeamAreMarkedInTheTableAndInTheBracket() {
        CupBoardView board = boardOf(sixteenTeamCupWithClosedTurns(2));

        List<CupTieView> tableTies = board.turns().stream()
                .flatMap(turn -> turn.ties().stream())
                .filter(CupTieView::userTie)
                .toList();
        List<CupTieView> bracketTies = board.bracketColumns().stream()
                .flatMap(column -> column.slots().stream())
                .filter(slot -> slot instanceof CupBracketSlotView.Played)
                .map(slot -> ((CupBracketSlotView.Played) slot).tie())
                .filter(CupTieView::userTie)
                .toList();

        assertThat(tableTies).extracting(CupTieView::homeTeam).containsExactly("t15", "t01");
        assertThat(bracketTies).extracting(CupTieView::homeTeam).containsExactlyInAnyOrder("t15", "t01");
    }

    @Test
    void theUserTeamThatRestsInATurnIsMarkedAsResting() {
        Cup cup = twentyTeamCupWithClosedTurns(1);

        CupTurnView resting = presenter.boardOf(cup, "t12").orElseThrow().turns().getFirst();
        CupTurnView playing = presenter.boardOf(cup, "t01").orElseThrow().turns().getFirst();

        assertThat(resting.userResting()).isTrue();
        assertThat(resting.ties()).noneMatch(CupTieView::userTie);
        assertThat(playing.userResting()).isFalse();
        assertThat(playing.ties()).filteredOn(CupTieView::userTie).hasSize(1);
    }

    @Test
    void aTurnWhoseTeamsDidNotWinTheEarlierTurnIsReportedAsInconsistent() {
        CupTurnResult earlier = turn(1, List.of(win("a", "b")));
        CupTurnResult later = turn(2, List.of(win("c", "d")));
        CupBracketArranger arranger = new CupBracketArranger();

        assertThatIllegalStateException()
                .isThrownBy(() -> arranger.arrange(List.of(earlier, later)))
                .withMessageContaining("won by c");
    }

    private CupBoardView boardOf(Cup cup) {
        return presenter.boardOf(cup, USER).orElseThrow();
    }

    private void assertEveryTieIsFedByTheAdjacentPair(CupBracketColumnView earlier, CupBracketColumnView later) {
        List<CupTieView> earlierTies = tiesOf(earlier);
        List<CupTieView> laterTies = tiesOf(later);
        for (int index = 0; index < laterTies.size(); index++) {
            CupTieView laterTie = laterTies.get(index);
            assertThat(earlierTies.get(2 * index).winner()).isEqualTo(laterTie.homeTeam());
            assertThat(earlierTies.get(2 * index + 1).winner()).isEqualTo(laterTie.awayTeam());
        }
    }

    private static List<CupTieView> tiesOf(CupBracketColumnView column) {
        return column.slots().stream()
                .map(slot -> ((CupBracketSlotView.Played) slot).tie())
                .toList();
    }

    private static List<String> labelsOf(CupBracketColumnView column) {
        return column.slots().stream()
                .map(CupBoardPresenterTest::labelOf)
                .toList();
    }

    private static String labelOf(CupBracketSlotView slot) {
        return switch (slot) {
            case CupBracketSlotView.Played played -> played.tie().homeTeam() + "-" + played.tie().awayTeam();
            case CupBracketSlotView.Empty empty -> EMPTY;
        };
    }

    private static Cup sixteenTeamCupWithClosedTurns(int closedTurns) {
        CupSchedule schedule = CupSchedule.spreadOver(16, 6);
        List<CupTurnResult> turns = sixteenTeamTurns();
        return cupWithClosedTurns(schedule, turns.subList(0, closedTurns));
    }

    private static Cup twentyTeamCupWithClosedTurns(int closedTurns) {
        CupSchedule schedule = CupSchedule.spreadOver(20, 7);
        List<CupTurnResult> turns = twentyTeamTurns();
        return cupWithClosedTurns(schedule, turns.subList(0, closedTurns));
    }

    private static Cup cupWithClosedTurns(CupSchedule schedule, List<CupTurnResult> turns) {
        Cup cup = Cup.scheduled(schedule);
        for (CupTurnResult turn : turns) {
            cup = cup.withClosedTurn(turn);
        }
        return cup;
    }

    private static List<CupTurnResult> sixteenTeamTurns() {
        List<CupTie> roundOfSixteen = List.of(win("t01", "t02"), win("t03", "t04"), win("t05", "t06"),
                win("t07", "t08"), win("t09", "t10"), win("t11", "t12"), win("t13", "t14"), win("t15", "t16"));
        List<CupTie> quarterfinals = List.of(win("t09", "t03"), win("t01", "t15"), win("t11", "t05"),
                win("t07", "t13"));
        List<CupTie> semifinals = List.of(win("t07", "t09"), win("t01", "t11"));
        List<CupTie> cupFinal = List.of(win("t01", "t07"));
        return List.of(turn(1, roundOfSixteen), turn(2, quarterfinals), turn(3, semifinals), turn(4, cupFinal));
    }

    private static List<CupTurnResult> twentyTeamTurns() {
        List<CupTie> preliminaryTies = List.of(win("t01", "t02"), win("t03", "t04"), win("t05", "t06"),
                win("t07", "t08"));
        List<String> byes = List.of("t09", "t10", "t11", "t12", "t13", "t14", "t15", "t16", "t17", "t18", "t19",
                "t20");
        List<CupTie> roundOfSixteen = List.of(win("t01", "t03"), win("t05", "t07"), win("t09", "t10"),
                win("t11", "t12"), win("t13", "t14"), win("t15", "t16"), win("t17", "t18"), win("t19", "t20"));
        CupTurnResult preliminary = new CupTurnResult(1, preliminaryTies, byes);
        return List.of(preliminary, turn(2, roundOfSixteen));
    }

    private static CupTurnResult turn(int number, List<CupTie> ties) {
        return new CupTurnResult(number, ties, List.of());
    }

    private static CupTie win(String winner, String loser) {
        return new CupTie(winner, loser, 1, 0, 0, 0, winner, CupDecision.FULL_TIME);
    }
}
