package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class SeasonNumberAndRatingsTest {

    private static final int REQUIRED_RESERVES = 4;
    private static final Formation FOUR_FOUR_TWO = new Formation(4, 4, 2, 0);
    private static final PlayerKey MIDFIELDER_OF_A1 = new PlayerKey("a1", "a1 midfielder");

    @Test
    void everyOldConstructorGivesSeasonNumberOneAndAnEmptyLedger() {
        League league = league();

        assertThat(new Season(league).seasonNumber()).isEqualTo(1);
        assertThat(new Season(league, List.of()).ratings()).isEqualTo(RatingLedger.EMPTY);
        assertThat(new Season(league, List.of(), Absences.none()).seasonNumber()).isEqualTo(1);
        assertThat(new Season(league, List.of(), Absences.none(), Cup.none()).ratings())
                .isEqualTo(RatingLedger.EMPTY);
    }

    @Test
    void startedGivesSeasonNumberOneAndStartedWithANumberGivesThatNumber() {
        League league = league();

        Season first = Season.started(league);
        Season third = Season.started(league, 3);

        assertThat(first.seasonNumber()).isEqualTo(1);
        assertThat(third.seasonNumber()).isEqualTo(3);
        assertThat(third.ratings()).isEqualTo(RatingLedger.EMPTY);
        assertThat(third.cup()).isEqualTo(first.cup());
        assertThat(third.closedRoundCount()).isZero();
    }

    @Test
    void theSeasonNumberMustStartFromOne() {
        League league = league();

        assertThatThrownBy(() -> Season.started(league, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("season number starts from 1, was 0");
        assertThatThrownBy(() -> new Season(league, List.of(), Absences.none(), Cup.none(), -2, RatingLedger.EMPTY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("season number starts from 1, was -2");
    }

    @Test
    void aMissingLedgerIsRejected() {
        League league = league();

        assertThatNullPointerException()
                .isThrownBy(() -> new Season(league, List.of(), Absences.none(), Cup.none(), 1, null))
                .withMessage("season ratings must not be null");
    }

    @Test
    void theConstructorWithNumberAndLedgerKeepsThem() {
        League league = league();
        RatingLedger ledger = RatingLedger.EMPTY.withMatch(matchOf("a1", "a1 midfielder", 90, 60));

        Season season = new Season(league, List.of(), Absences.none(), Cup.none(), 4, ledger);

        assertThat(season.seasonNumber()).isEqualTo(4);
        assertThat(season.ratings()).isEqualTo(ledger);
        assertThat(season.userLineup()).isEmpty();
    }

    @Test
    void theConstructorWithALineupKeepsLineupNumberAndLedger() {
        League league = rosterLeague().withUserTeam("a1");
        LineupDraft draft = completeDraftOf(league.teamNamed("a1").squad());
        RatingLedger ledger = RatingLedger.EMPTY.withMatch(matchOf("a1", "a1 MIDFIELDER 1", 90, 60));

        Season season = new Season(league, List.of(), Absences.none(), Cup.none(), draft, 2, ledger);

        assertThat(season.userLineup()).contains(draft);
        assertThat(season.seasonNumber()).isEqualTo(2);
        assertThat(season.ratings()).isEqualTo(ledger);
    }

    @Test
    void closeRoundWithRatingsAddsThemToTheLedger() {
        League league = league();
        Season season = new Season(league);
        MatchRatings first = matchOf("a1", "a1 midfielder", 90, 60);
        MatchRatings second = matchOf("a1", "a1 midfielder", 30, 90);

        season.closeRound(resultsOfRound(league, 1), Absences.none(), List.of(first, second));

        assertThat(season.closedRoundCount()).isEqualTo(1);
        assertThat(season.ratings().performanceOf(MIDFIELDER_OF_A1))
                .contains(new SeasonPerformance(2, 120, 8100));
    }

    @Test
    void theRatingsOfTwoRoundsAccumulate() {
        League league = league();
        Season season = new Season(league);

        season.closeRound(resultsOfRound(league, 1), Absences.none(), List.of(matchOf("a1", "a1 midfielder", 90, 60)));
        season.closeRound(resultsOfRound(league, 2), Absences.none(), List.of(matchOf("a1", "a1 midfielder", 90, 70)));

        assertThat(season.ratings().performanceOf(MIDFIELDER_OF_A1))
                .contains(new SeasonPerformance(2, 180, 90 * 60 + 90 * 70));
    }

    @Test
    void theClosingMethodsWithoutRatingsLeaveTheLedgerUntouched() {
        League league = league();
        Season season = new Season(league);

        season.closeRound(resultsOfRound(league, 1));
        season.closeRound(resultsOfRound(league, 2), Absences.none());

        assertThat(season.ratings()).isEqualTo(RatingLedger.EMPTY);
    }

    @Test
    void aFailedCloseDoesNotChangeTheLedger() {
        League league = league();
        Season season = new Season(league);
        List<MatchResult> wrongRound = resultsOfRound(league, 2);

        assertThatThrownBy(() -> season.closeRound(wrongRound, Absences.none(), List.of(matchOf("a1", "a1 midfielder", 90, 60))))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.ratings()).isEqualTo(RatingLedger.EMPTY);
        assertThat(season.closedRoundCount()).isZero();
    }

    @Test
    void missingOrNullRatingsAreRejected() {
        League league = league();
        Season season = new Season(league);
        List<MatchResult> results = resultsOfRound(league, 1);
        List<MatchRatings> withNull = new ArrayList<>();
        withNull.add(null);

        assertThatNullPointerException()
                .isThrownBy(() -> season.closeRound(results, Absences.none(), null))
                .withMessage("round ratings must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> season.closeRound(results, Absences.none(), withNull))
                .withMessage("round ratings must not contain null");
        assertThat(season.closedRoundCount()).isZero();
    }

    private static MatchRatings matchOf(String team, String player, int minutes, int tenths) {
        PlayerRating rating = new PlayerRating(team, player, Role.MIDFIELDER, minutes, tenths);
        return new MatchRatings(List.of(rating), List.of());
    }

    private League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }

    private League rosterLeague() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        return new League(7L, List.of(group), null);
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

    private LineupDraft completeDraftOf(Squad squad) {
        LineupDraft draft = LineupDraft.empty(FOUR_FOUR_TWO, REQUIRED_RESERVES)
                .withLetter(RosterSquads.player(squad, Role.GOALKEEPER, 1), LineupLetter.GOALKEEPER);
        draft = withLetters(draft, squad, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        draft = withLetters(draft, squad, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        draft = withLetters(draft, squad, Role.FORWARD, 2, LineupLetter.FORWARD);
        return RosterSquads.withReserves(draft, squad, REQUIRED_RESERVES);
    }

    private LineupDraft withLetters(LineupDraft draft, Squad squad, Role role, int count, LineupLetter letter) {
        LineupDraft updated = draft;
        for (int number = 1; number <= count; number++) {
            updated = updated.withLetter(RosterSquads.player(squad, role, number), letter);
        }
        return updated;
    }
}
