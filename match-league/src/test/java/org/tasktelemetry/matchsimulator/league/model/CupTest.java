package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;

class CupTest {

    private static final List<String> LEAGUE_ORDER = List.of("A", "B", "C", "D", "E");

    private static CupTie homeWin(String home, String away) {
        return new CupTie(home, away, 1, 0, 0, 0, home, CupDecision.FULL_TIME);
    }

    private static CupTurnResult firstTurnOfFive() {
        return new CupTurnResult(1, List.of(homeWin("A", "B")), List.of("C", "D", "E"));
    }

    private static CupTurnResult secondTurnOfFive() {
        return new CupTurnResult(2, List.of(homeWin("C", "D"), homeWin("A", "E")), List.of());
    }

    private static CupTurnResult finalOfFive() {
        CupTie finalTie = new CupTie("C", "A", 1, 1, 4, 5, "A", CupDecision.PENALTIES);
        return new CupTurnResult(3, List.of(finalTie), List.of());
    }

    private static Cup fiveTeamCup() {
        return Cup.scheduled(CupSchedule.spreadOver(5, 20));
    }

    @Test
    void noneIsNotScheduledAndHasNoNextTurnNorWinner() {
        Cup none = Cup.none();

        assertThat(none.isScheduled()).isFalse();
        assertThat(none.isComplete()).isFalse();
        assertThat(none.turnCount()).isZero();
        assertThat(none.nextTurn()).isEmpty();
        assertThat(none.winner()).isEmpty();
        assertThat(none.survivors(LEAGUE_ORDER)).containsExactlyElementsOf(LEAGUE_ORDER);
    }

    @Test
    void aScheduledCupStartsWithTheFirstTurnNext() {
        Cup cup = fiveTeamCup();

        assertThat(cup.isScheduled()).isTrue();
        assertThat(cup.turnCount()).isEqualTo(3);
        assertThat(cup.nextTurn()).isEqualTo(OptionalInt.of(1));
        assertThat(cup.closedTurns()).isEmpty();
    }

    @Test
    void turnsCloseInOrderAndTheNextTurnAdvances() {
        Cup cup = fiveTeamCup().withClosedTurn(firstTurnOfFive());

        assertThat(cup.nextTurn()).isEqualTo(OptionalInt.of(2));
        assertThat(cup.isComplete()).isFalse();
        assertThatThrownBy(() -> cup.withClosedTurn(finalOfFive()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("cup turns are closed in order, expected turn 2, found 3");
    }

    @Test
    void theOriginalCupIsNotChangedByClosingATurn() {
        Cup cup = fiveTeamCup();

        cup.withClosedTurn(firstTurnOfFive());

        assertThat(cup.closedTurns()).isEmpty();
    }

    @Test
    void aTurnBeyondTheCalendarIsRejected() {
        Cup complete = fiveTeamCup()
                .withClosedTurn(firstTurnOfFive())
                .withClosedTurn(secondTurnOfFive())
                .withClosedTurn(finalOfFive());
        CupTurnResult extra = new CupTurnResult(4, List.of(homeWin("A", "C")), List.of());

        assertThatThrownBy(() -> complete.withClosedTurn(extra))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a cup of 3 turns cannot have 4 closed turns");
        assertThatThrownBy(() -> Cup.none().withClosedTurn(firstTurnOfFive()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aLoserThatPlaysAgainIsRejected() {
        Cup afterFirstTurn = fiveTeamCup().withClosedTurn(firstTurnOfFive());
        CupTurnResult loserReturns = new CupTurnResult(2, List.of(homeWin("B", "C"), homeWin("D", "E")), List.of());

        assertThatThrownBy(() -> afterFirstTurn.withClosedTurn(loserReturns))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("an eliminated team cannot play again, B appears in turn 2");
    }

    @Test
    void survivorsKeepTheOrderOfTheListReceivedAndDropTheLosers() {
        Cup cup = fiveTeamCup()
                .withClosedTurn(firstTurnOfFive())
                .withClosedTurn(secondTurnOfFive());

        assertThat(cup.survivors(LEAGUE_ORDER)).containsExactly("A", "C");
        assertThat(cup.survivors(List.of("C", "E", "A"))).containsExactly("C", "A");
    }

    @Test
    void theWinnerExistsOnlyWhenTheCupIsComplete() {
        Cup afterSecondTurn = fiveTeamCup()
                .withClosedTurn(firstTurnOfFive())
                .withClosedTurn(secondTurnOfFive());
        Cup complete = afterSecondTurn.withClosedTurn(finalOfFive());

        assertThat(afterSecondTurn.winner()).isEmpty();
        assertThat(complete.isComplete()).isTrue();
        assertThat(complete.nextTurn()).isEmpty();
        assertThat(complete.winner()).contains("A");
    }

    @Test
    void aCompleteCupWhoseFinalIsNotASingleTieIsRejected() {
        Cup oneTurn = Cup.scheduled(CupSchedule.spreadOver(2, 10));
        CupTurnResult twoTies = new CupTurnResult(1, List.of(homeWin("A", "B"), homeWin("C", "D")), List.of());

        assertThatThrownBy(() -> oneTurn.withClosedTurn(twoTies))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("the final turn of a cup is one tie without byes, found 2 ties and 0 byes");
    }

    @Test
    void eliminationTurnIsTheTurnOfTheDefeat() {
        Cup cup = fiveTeamCup()
                .withClosedTurn(firstTurnOfFive())
                .withClosedTurn(secondTurnOfFive())
                .withClosedTurn(finalOfFive());

        assertThat(cup.eliminationTurnOf("B")).isEqualTo(OptionalInt.of(1));
        assertThat(cup.eliminationTurnOf("D")).isEqualTo(OptionalInt.of(2));
        assertThat(cup.eliminationTurnOf("C")).isEqualTo(OptionalInt.of(3));
        assertThat(cup.eliminationTurnOf("A")).isEmpty();
        assertThat(cup.eliminationTurnOf("Z")).isEmpty();
    }

    @Test
    void turnsPlayedByCountTiesAndNotByes() {
        Cup cup = fiveTeamCup()
                .withClosedTurn(firstTurnOfFive())
                .withClosedTurn(secondTurnOfFive())
                .withClosedTurn(finalOfFive());

        assertThat(cup.turnsPlayedBy("A")).isEqualTo(3);
        assertThat(cup.turnsPlayedBy("B")).isEqualTo(1);
        assertThat(cup.turnsPlayedBy("C")).isEqualTo(2);
        assertThat(cup.turnsPlayedBy("E")).isEqualTo(1);
        assertThat(cup.turnsPlayedBy("Z")).isZero();
    }
}
