package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;

class SeasonCupTest {

    private static final int ROUND_COUNT = 6;
    private static final List<String> TEAMS = List.of("a1", "a2", "a3", "a4", "b1", "b2", "b3", "b4");

    @Test
    void aStartedSeasonHasAScheduledCupAndNoPendingTurn() {
        Season season = Season.started(league());

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.cup().turnCount()).isEqualTo(3);
        assertThat(season.cup().schedule().turnsAfterRound()).containsExactly(1, 3, 5);
        assertThat(season.pendingCupTurn()).isEmpty();
        assertThat(season.cupSurvivors()).containsExactlyElementsOf(TEAMS);
    }

    @Test
    void startedRejectsALeagueWithTooFewRoundsForTheCup() {
        League league = leagueWithTwoRounds();

        assertThatThrownBy(() -> Season.started(league))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("rounds");
    }

    @Test
    void theSeasonConstructorsWithoutTheCupGiveNoCup() {
        Season season = new Season(league());

        assertThat(season.cup()).isEqualTo(Cup.none());
        assertThat(season.pendingCupTurn()).isEmpty();
        assertThat(season.cupSurvivors()).containsExactlyElementsOf(TEAMS);
    }

    @Test
    void aTurnIsPendingWhenTheClosedRoundsReachTheRoundOfItsCalendar() {
        Season season = Season.started(league());

        season.closeRound(resultsOfRound(1));

        assertThat(season.pendingCupTurn()).isEqualTo(OptionalInt.of(1));
    }

    @Test
    void closingARoundIsRejectedWhileATurnIsPendingWithoutAnyEffect() {
        Season season = Season.started(league());
        season.closeRound(resultsOfRound(1));

        assertThatThrownBy(() -> season.closeRound(resultsOfRound(2)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cup turn 1")
                .hasMessageContaining("round 1")
                .hasMessageContaining("round 2");

        assertThat(season.closedRoundCount()).isEqualTo(1);
    }

    @Test
    void closingARoundWithAbsencesIsRejectedWhileATurnIsPending() {
        Season season = Season.started(league());
        season.closeRound(resultsOfRound(1));
        List<MatchResult> secondRound = resultsOfRound(2);
        Absences none = Absences.none();

        assertThatThrownBy(() -> season.closeRound(secondRound, none))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cup turn 1");
    }

    @Test
    void closingATurnWithoutAPendingTurnIsRejected() {
        Season season = Season.started(league());
        CupTurnResult firstTurn = homeWinsTurn(1, TEAMS);

        assertThatThrownBy(() -> season.closeCupTurn(firstTurn))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no cup turn is pending");
    }

    @Test
    void closingATurnOtherThanThePendingOneIsRejectedWithoutAnyEffect() {
        Season season = seasonWithPendingFirstTurn();
        CupTurnResult secondTurn = homeWinsTurn(2, List.of("a1", "a3", "b1", "b3"));

        assertThatThrownBy(() -> season.closeCupTurn(secondTurn))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only cup turn 1");

        assertThat(season.cup().closedTurns()).isEmpty();
        assertThat(season.pendingCupTurn()).isEqualTo(OptionalInt.of(1));
    }

    @Test
    void aTurnWithATeamNotInTheCupIsRejectedWithoutAnyEffect() {
        Season season = seasonWithPendingFirstTurn();
        List<String> withOutsider = new ArrayList<>(TEAMS);
        withOutsider.set(0, "zz");
        CupTurnResult turn = homeWinsTurn(1, withOutsider);

        assertThatThrownBy(() -> season.closeCupTurn(turn))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zz");

        assertThat(season.cup().closedTurns()).isEmpty();
        assertThat(season.pendingCupTurn()).isEqualTo(OptionalInt.of(1));
    }

    @Test
    void aTurnMissingASurvivorIsRejectedWithoutAnyEffect() {
        Season season = seasonWithPendingFirstTurn();
        CupTurnResult turn = homeWinsTurn(1, TEAMS.subList(0, 6));

        assertThatThrownBy(() -> season.closeCupTurn(turn))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("missing")
                .hasMessageContaining("b3");

        assertThat(season.cup().closedTurns()).isEmpty();
    }

    @Test
    void anEliminatedTeamCannotPlayTheNextTurn() {
        Season season = seasonWithPendingFirstTurn();
        season.closeCupTurn(homeWinsTurn(1, TEAMS));
        closeRounds(season, 2, 3);
        CupTurnResult turn = homeWinsTurn(2, List.of("a1", "a2", "b1", "b3"));

        assertThatThrownBy(() -> season.closeCupTurn(turn))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a2");

        assertThat(season.cup().closedTurns()).hasSize(1);
    }

    @Test
    void aRepeatedTeamCannotFormATurnResult() {
        List<String> repeated = List.of("a1", "a2", "a1", "a3", "b1", "b2", "b3", "b4");

        assertThatThrownBy(() -> homeWinsTurn(1, repeated))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a1");
    }

    @Test
    void aWinnerOutsideTheTieCannotBeBuilt() {
        assertThatThrownBy(() -> new CupTie("a1", "a2", 1, 0, 0, 0, "zz", CupDecision.FULL_TIME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zz");
    }

    @Test
    void closingATurnNeedsAResult() {
        Season season = seasonWithPendingFirstTurn();

        assertThatNullPointerException().isThrownBy(() -> season.closeCupTurn(null))
                .withMessage("cup turn result must not be null");
    }

    @Test
    void survivorsStayInLeagueOrderWhateverTheOrderOfTheTies() {
        Season season = seasonWithPendingFirstTurn();
        List<String> reversed = new ArrayList<>(TEAMS);
        Collections.reverse(reversed);

        season.closeCupTurn(homeWinsTurn(1, reversed));

        assertThat(season.cupSurvivors()).containsExactly("a2", "a4", "b2", "b4");
        assertThat(season.pendingCupTurn()).isEmpty();
    }

    @Test
    void turnsCloseInOrderUntilTheFinalGivesTheWinner() {
        Season season = Season.started(league());

        closeRounds(season, 1, 1);
        season.closeCupTurn(homeWinsTurn(1, season.cupSurvivors()));
        closeRounds(season, 2, 3);
        assertThat(season.pendingCupTurn()).isEqualTo(OptionalInt.of(2));
        season.closeCupTurn(homeWinsTurn(2, season.cupSurvivors()));
        closeRounds(season, 4, 5);
        assertThat(season.pendingCupTurn()).isEqualTo(OptionalInt.of(3));
        assertThat(season.cup().winner()).isEmpty();
        season.closeCupTurn(homeWinsTurn(3, season.cupSurvivors()));
        closeRounds(season, 6, 6);

        assertThat(season.isOver()).isTrue();
        assertThat(season.cup().isComplete()).isTrue();
        assertThat(season.cup().winner()).contains("a1");
        assertThat(season.pendingCupTurn()).isEmpty();
    }

    @Test
    void aSeasonCanBeRebuiltWithTheClosedTurnsOfItsCup() {
        Cup cup = cupWithFirstTurnClosed(TEAMS);

        Season season = new Season(league(), closedRounds(1), Absences.none(), cup);

        assertThat(season.pendingCupTurn()).isEmpty();
        assertThat(season.cupSurvivors()).containsExactly("a1", "a3", "b1", "b3");
    }

    @Test
    void aSeasonCanBeRebuiltWithAPendingTurn() {
        Cup cup = Cup.scheduled(CupSchedule.spreadOver(TEAMS.size(), ROUND_COUNT));

        Season season = new Season(league(), closedRounds(1), Absences.none(), cup);

        assertThat(season.pendingCupTurn()).isEqualTo(OptionalInt.of(1));
    }

    @Test
    void aSeasonWithAClosedTurnNotYetDueIsRejected() {
        Cup cup = cupWithFirstTurnClosed(TEAMS);
        List<List<MatchResult>> noRounds = List.of();
        Absences none = Absences.none();
        League league = league();

        assertThatThrownBy(() -> new Season(league, noRounds, none, cup))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cup turn 1")
                .hasMessageContaining("round 1");
    }

    @Test
    void aSeasonWithRoundsClosedBeyondAnOpenTurnIsRejected() {
        Cup cup = Cup.scheduled(CupSchedule.spreadOver(TEAMS.size(), ROUND_COUNT));
        List<List<MatchResult>> twoRounds = closedRounds(2);
        Absences none = Absences.none();
        League league = league();

        assertThatThrownBy(() -> new Season(league, twoRounds, none, cup))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cup turn 1");
    }

    @Test
    void aSeasonWithATurnOfTeamsOutsideTheLeagueIsRejected() {
        List<String> withOutsider = new ArrayList<>(TEAMS);
        withOutsider.set(0, "zz");
        Cup cup = cupWithFirstTurnClosed(withOutsider);
        List<List<MatchResult>> oneRound = closedRounds(1);
        Absences none = Absences.none();
        League league = league();

        assertThatThrownBy(() -> new Season(league, oneRound, none, cup))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zz");
    }

    @Test
    void aSeasonWithATurnIncoherentWithTheSurvivorsIsRejected() {
        List<String> onlyTheFirstGroup = TEAMS.subList(0, 4);
        Cup cup = cupWithFirstTurnClosed(onlyTheFirstGroup);
        List<List<MatchResult>> oneRound = closedRounds(1);
        Absences none = Absences.none();
        League league = league();

        assertThatThrownBy(() -> new Season(league, oneRound, none, cup))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void aFinishedSeasonWithAnIncompleteCupIsRejected() {
        CupSchedule lateTurn = new CupSchedule(List.of(ROUND_COUNT));
        Cup cup = Cup.scheduled(lateTurn);
        List<List<MatchResult>> allRounds = closedRounds(ROUND_COUNT);
        Absences none = Absences.none();
        League league = league();

        assertThatThrownBy(() -> new Season(league, allRounds, none, cup))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cup is not complete");
    }

    @Test
    void aSeasonNeedsACup() {
        List<List<MatchResult>> noRounds = List.of();
        Absences none = Absences.none();
        League league = league();

        assertThatNullPointerException().isThrownBy(() -> new Season(league, noRounds, none, (Cup) null))
                .withMessage("season cup must not be null");
    }

    private Season seasonWithPendingFirstTurn() {
        Season season = Season.started(league());
        season.closeRound(resultsOfRound(1));
        return season;
    }

    private void closeRounds(Season season, int firstRound, int lastRound) {
        for (int round = firstRound; round <= lastRound; round++) {
            season.closeRound(resultsOfRound(round));
        }
    }

    private List<List<MatchResult>> closedRounds(int count) {
        List<List<MatchResult>> rounds = new ArrayList<>();
        for (int round = 1; round <= count; round++) {
            rounds.add(resultsOfRound(round));
        }
        return rounds;
    }

    private Cup cupWithFirstTurnClosed(List<String> teamsInTies) {
        CupSchedule schedule = CupSchedule.spreadOver(TEAMS.size(), ROUND_COUNT);
        CupTurnResult firstTurn = homeWinsTurn(1, teamsInTies);
        return Cup.scheduled(schedule).withClosedTurn(firstTurn);
    }

    private static CupTurnResult homeWinsTurn(int turn, List<String> teams) {
        List<CupTie> ties = new ArrayList<>();
        for (int index = 0; index < teams.size(); index += 2) {
            String home = teams.get(index);
            String away = teams.get(index + 1);
            ties.add(new CupTie(home, away, 1, 0, 0, 0, home, CupDecision.FULL_TIME));
        }
        List<String> noByes = List.of();
        return new CupTurnResult(turn, ties, noByes);
    }

    private League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }

    private League leagueWithTwoRounds() {
        List<LeagueTeam> teams = TestSquads.teams("a1", "a2", "a3", "a4");
        List<List<Fixture>> rounds = List.of(
                List.of(new Fixture("a1", "a2"), new Fixture("a3", "a4")),
                List.of(new Fixture("a2", "a1"), new Fixture("a4", "a3")));
        SeasonCalendar calendar = new SeasonCalendar(rounds);
        LeagueGroup group = new LeagueGroup("A", 1, teams, calendar);
        return new League(7L, List.of(group), null);
    }

    private List<MatchResult> resultsOfRound(int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league().groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(round)) {
                results.add(new MatchResult(round, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }
}
