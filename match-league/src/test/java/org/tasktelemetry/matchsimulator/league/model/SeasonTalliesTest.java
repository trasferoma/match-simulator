package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestLedgers;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.MatchTallies;
import org.tasktelemetry.matchsimulator.summary.PlayerTally;

class SeasonTalliesTest {

    private static final String A1_FORWARD = "a1 forward";
    private static final String A2_GOALKEEPER = "a2 goalkeeper";
    private static final String YOUTH_PLAYER = "Primavera Esposito";
    private static final League LEAGUE = leagueOfTwoGroups();
    private static final PlayerId A1_FORWARD_ID = LEAGUE.idOf("a1", A1_FORWARD);
    private static final PlayerId A2_GOALKEEPER_ID = LEAGUE.idOf("a2", A2_GOALKEEPER);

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

        assertThat(season.tallies().tallyOf(A1_FORWARD_ID)).contains(new SeasonTally(2, 135, 3, 0, 0));
        assertThat(season.tallies().tallyOf(A2_GOALKEEPER_ID)).contains(new SeasonTally(1, 90, 0, 90, 2));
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
        assertThat(season.tallies().entries()).containsOnlyKeys(A1_FORWARD_ID);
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
        TallyLedger recorded = TestLedgers.talliesOfMatch(league(),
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
        TallyLedger ledger = TestLedgers.talliesOfMatch(league(),
                new MatchTallies(List.of(tally("a1", A1_FORWARD, 90, 1, 0, 0)), List.of()));

        season.recordTallies(ledger);

        assertThat(season.tallies()).isEqualTo(ledger);
    }

    @Test
    void recordTalliesRejectsAnIdOutsideTheRosters() {
        Season season = new Season(league());
        PlayerId outsider = PlayerId.of(league().nextPlayerId() + 1);
        TallyLedger ledger = TallyLedger.EMPTY.withTally(outsider, new SeasonTally(1, 20, 0, 0, 0));

        assertThatThrownBy(() -> season.recordTallies(ledger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("ledger names a player who is not in any roster: " + outsider.value());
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

        assertThat(first.tallies().entries()).containsOnlyKeys(A1_FORWARD_ID);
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

    private static League leagueOfTwoGroups() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }

    private League league() {
        return LEAGUE;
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
