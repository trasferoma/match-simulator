package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class SeasonRatingsTest {

    private static final String A1_MIDFIELDER = "a1 midfielder";
    private static final String A2_FORWARD = "a2 forward";
    private static final String YOUTH_PLAYER = "Primavera Esposito";
    private static final PlayerKey A1_MIDFIELDER_KEY = new PlayerKey("a1", A1_MIDFIELDER);
    private static final PlayerKey A2_FORWARD_KEY = new PlayerKey("a2", A2_FORWARD);

    @Test
    void theRatingsOfBothSidesOfEveryMatchEnterTheLedger() {
        League league = league();
        Season season = new Season(league);
        MatchRatings match = new MatchRatings(
                List.of(rating("a1", A1_MIDFIELDER, 90, 60)),
                List.of(rating("a2", A2_FORWARD, 70, 80)));

        season.closeRound(resultsOfRound(league, 1), Absences.none(), List.of(match));

        assertThat(season.ratings().entries()).containsOnlyKeys(A1_MIDFIELDER_KEY, A2_FORWARD_KEY);
        assertThat(season.ratings().performanceOf(A2_FORWARD_KEY)).contains(new SeasonPerformance(1, 70, 5600));
    }

    @Test
    void aTeamThatIsNotInTheLeagueIsRejectedAndNothingChanges() {
        League league = league();
        Season season = new Season(league);
        List<MatchResult> results = resultsOfRound(league, 1);
        MatchRatings withUnknownTeam = new MatchRatings(
                List.of(rating("a1", A1_MIDFIELDER, 90, 60)),
                List.of(rating("zz", "zz forward", 90, 60)));
        List<MatchRatings> ratings = List.of(withUnknownTeam);

        assertThatThrownBy(() -> season.closeRound(results, Absences.none(), ratings))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("rating names an unknown team: zz");

        assertThat(season.closedRoundCount()).isZero();
        assertThat(season.ratings()).isEqualTo(RatingLedger.EMPTY);
    }

    @Test
    void aPlayerOutsideTheRosterOfAnExistingTeamIsDiscardedWithoutError() {
        League league = league();
        Season season = new Season(league);
        MatchRatings match = new MatchRatings(
                List.of(rating("a1", A1_MIDFIELDER, 90, 60), rating("a1", YOUTH_PLAYER, 45, 70)),
                List.of(rating("a2", A2_FORWARD, 90, 50)));

        season.closeRound(resultsOfRound(league, 1), Absences.none(), List.of(match));

        assertThat(season.closedRoundCount()).isEqualTo(1);
        assertThat(season.ratings().entries()).containsOnlyKeys(A1_MIDFIELDER_KEY, A2_FORWARD_KEY);
        assertThat(season.ratings().performanceOf(new PlayerKey("a1", YOUTH_PLAYER))).isEmpty();
    }

    @Test
    void aMatchOfOnlyDiscardedPlayersLeavesTheLedgerEmpty() {
        League league = league();
        Season season = new Season(league);
        MatchRatings match = new MatchRatings(List.of(rating("a1", YOUTH_PLAYER, 45, 70)), List.of());

        season.closeRound(resultsOfRound(league, 1), Absences.none(), List.of(match));

        assertThat(season.ratings()).isEqualTo(RatingLedger.EMPTY);
    }

    @Test
    void aCupTurnDoesNotTouchTheLedger() {
        League league = league();
        Season season = Season.started(league);
        MatchRatings match = new MatchRatings(List.of(rating("a1", A1_MIDFIELDER, 90, 60)), List.of());
        season.closeRound(resultsOfRound(league, 1), Absences.none(), List.of(match));
        RatingLedger beforeTheTurn = season.ratings();

        season.closeCupTurn(homeWinsTurn(1, season.cupSurvivors()));

        assertThat(season.cup().closedTurns()).hasSize(1);
        assertThat(season.ratings()).isEqualTo(beforeTheTurn);
    }

    @Test
    void theConstructorAcceptsALedgerOfPlayersInTheRosters() {
        League league = league();
        RatingLedger ledger = RatingLedger.EMPTY.withMatch(
                new MatchRatings(List.of(rating("a1", A1_MIDFIELDER, 90, 60)), List.of()));

        Season season = new Season(league, List.of(), Absences.none(), Cup.none(), 2, ledger);

        assertThat(season.ratings()).isEqualTo(ledger);
    }

    @Test
    void theConstructorRejectsALedgerOfAnUnknownTeam() {
        League league = league();
        RatingLedger ledger = RatingLedger.EMPTY.withMatch(
                new MatchRatings(List.of(rating("zz", "zz forward", 90, 60)), List.of()));

        assertThatThrownBy(() -> new Season(league, List.of(), Absences.none(), Cup.none(), 1, ledger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("ledger names an unknown team: zz");
    }

    @Test
    void theConstructorRejectsALedgerOfAPlayerOutsideTheRoster() {
        League league = league();
        RatingLedger ledger = RatingLedger.EMPTY.withMatch(
                new MatchRatings(List.of(rating("a1", YOUTH_PLAYER, 45, 70)), List.of()));

        assertThatThrownBy(() -> new Season(league, List.of(), Absences.none(), Cup.none(), 1, ledger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("ledger names a player who is not in the roster of a1: " + YOUTH_PLAYER);
    }

    private static PlayerRating rating(String team, String player, int minutes, int tenths) {
        return new PlayerRating(team, player, Role.MIDFIELDER, minutes, tenths);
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
