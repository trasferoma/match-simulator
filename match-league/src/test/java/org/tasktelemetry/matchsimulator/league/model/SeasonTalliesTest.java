package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.MatchTallies;
import org.tasktelemetry.matchsimulator.summary.PlayerTally;

class SeasonTalliesTest {

    private static final String A1_FORWARD = "a1 forward";
    private static final String A2_GOALKEEPER = "a2 goalkeeper";
    private static final String YOUTH_PLAYER = "Primavera Esposito";
    private static final PlayerKey A1_FORWARD_KEY = new PlayerKey("a1", A1_FORWARD);
    private static final PlayerKey A2_GOALKEEPER_KEY = new PlayerKey("a2", A2_GOALKEEPER);

    @Test
    void theTalliesOfAllTheMatchesOfTheRoundEnterTheLedger() {
        League league = league();
        Season season = new Season(league);
        MatchTallies first = new MatchTallies(
                List.of(tally("a1", A1_FORWARD, 90, 2, 0, 0)),
                List.of(tally("a2", A2_GOALKEEPER, 90, 0, 90, 2)));
        MatchTallies second = new MatchTallies(
                List.of(tally("a1", A1_FORWARD, 45, 1, 0, 0)),
                List.of());

        season.closeRound(resultsOfRound(league, 1), Absences.none(), List.of(), List.of(first, second));

        assertThat(season.tallies().tallyOf(A1_FORWARD_KEY)).contains(new SeasonTally(2, 135, 3, 0, 0));
        assertThat(season.tallies().tallyOf(A2_GOALKEEPER_KEY)).contains(new SeasonTally(1, 90, 0, 90, 2));
    }

    @Test
    void aPlayerOutsideTheRosterOfAnExistingTeamIsDiscardedWithoutError() {
        League league = league();
        Season season = new Season(league);
        MatchTallies match = new MatchTallies(
                List.of(tally("a1", A1_FORWARD, 90, 1, 0, 0), tally("a1", YOUTH_PLAYER, 20, 0, 0, 0)),
                List.of());

        season.closeRound(resultsOfRound(league, 1), Absences.none(), List.of(), List.of(match));

        assertThat(season.closedRoundCount()).isEqualTo(1);
        assertThat(season.tallies().entries()).containsOnlyKeys(A1_FORWARD_KEY);
    }

    @Test
    void aTeamThatIsNotInTheLeagueIsRejectedAndNothingChanges() {
        League league = league();
        Season season = new Season(league);
        List<MatchResult> results = resultsOfRound(league, 1);
        MatchTallies withUnknownTeam = new MatchTallies(
                List.of(tally("a1", A1_FORWARD, 90, 1, 0, 0)),
                List.of(tally("zz", "zz forward", 90, 0, 0, 0)));
        List<MatchTallies> tallies = List.of(withUnknownTeam);
        List<MatchRatings> noRatings = List.of();

        assertThatThrownBy(() -> season.closeRound(results, Absences.none(), noRatings, tallies))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("tally names an unknown team: zz");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.tallies()).isEqualTo(TallyLedger.EMPTY);
    }

    @Test
    void theClosuresWithoutTalliesLeaveTheLedgerAsItIs() {
        League league = league();
        Season season = new Season(league);
        TallyLedger recorded = TallyLedger.EMPTY.withMatch(
                new MatchTallies(List.of(tally("a1", A1_FORWARD, 90, 1, 0, 0)), List.of()));
        season.recordTallies(recorded);

        season.closeRound(resultsOfRound(league, 1));
        season.closeRound(resultsOfRound(league, 2), Absences.none());
        season.closeRound(resultsOfRound(league, 3), Absences.none(), List.of());

        assertThat(season.closedRoundCount()).isEqualTo(3);
        assertThat(season.tallies()).isEqualTo(recorded);
    }

    @Test
    void aCupTurnDoesNotTouchTheLedger() {
        League league = league();
        Season season = Season.started(league);
        MatchTallies match = new MatchTallies(List.of(tally("a1", A1_FORWARD, 90, 1, 0, 0)), List.of());
        season.closeRound(resultsOfRound(league, 1), Absences.none(), List.of(), List.of(match));
        TallyLedger beforeTheTurn = season.tallies();

        season.closeCupTurn(homeWinsTurn(1, season.cupSurvivors()));

        assertThat(season.cup().closedTurns()).hasSize(1);
        assertThat(season.tallies()).isEqualTo(beforeTheTurn);
    }

    @Test
    void recordTalliesReplacesTheLedgerEvenBeforeTheFirstRound() {
        Season season = new Season(league());
        TallyLedger ledger = TallyLedger.EMPTY.withMatch(
                new MatchTallies(List.of(tally("a1", A1_FORWARD, 90, 1, 0, 0)), List.of()));

        season.recordTallies(ledger);

        assertThat(season.tallies()).isEqualTo(ledger);
    }

    @Test
    void recordTalliesRejectsATeamThatIsNotInTheLeague() {
        Season season = new Season(league());
        TallyLedger ledger = TallyLedger.EMPTY.withMatch(
                new MatchTallies(List.of(tally("zz", "zz forward", 90, 1, 0, 0)), List.of()));

        assertThatThrownBy(() -> season.recordTallies(ledger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("ledger names an unknown team: zz");
        assertThat(season.tallies()).isEqualTo(TallyLedger.EMPTY);
    }

    @Test
    void recordTalliesRejectsAPlayerOutsideTheRoster() {
        Season season = new Season(league());
        TallyLedger ledger = TallyLedger.EMPTY.withMatch(
                new MatchTallies(List.of(tally("a1", YOUTH_PLAYER, 20, 0, 0, 0)), List.of()));

        assertThatThrownBy(() -> season.recordTallies(ledger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("ledger names a player who is not in the roster of a1: " + YOUTH_PLAYER);
        assertThat(season.tallies()).isEqualTo(TallyLedger.EMPTY);
    }

    @Test
    void aStartedSeasonHasAnEmptyLedger() {
        Season season = Season.started(league());

        assertThat(season.tallies()).isEqualTo(TallyLedger.EMPTY);
    }

    @Test
    void twoSeasonsDoNotShareTheLedger() {
        League league = league();
        Season first = Season.started(league);
        Season second = Season.started(league);
        MatchTallies match = new MatchTallies(List.of(tally("a1", A1_FORWARD, 90, 1, 0, 0)), List.of());

        first.closeRound(resultsOfRound(league, 1), Absences.none(), List.of(), List.of(match));

        assertThat(first.tallies().entries()).containsOnlyKeys(A1_FORWARD_KEY);
        assertThat(second.tallies()).isEqualTo(TallyLedger.EMPTY);
    }

    private static PlayerTally tally(String team, String player, int minutes, int goals, int goalkeeperMinutes,
            int goalsConceded) {
        return new PlayerTally(team, player, minutes, goals, goalkeeperMinutes, goalsConceded);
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

    private List<MatchResult> resultsOfRound(League league, int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(round)) {
                results.add(new MatchResult(round, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }
}
