package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;

class SeasonManagementTest {

    private static final List<String> TEAMS = List.of("a1", "a2", "a3", "a4", "b1", "b2", "b3", "b4");

    @Test
    void everyOldConstructorGivesTheOpeningApproval() {
        League league = league();
        ManagementApproval opening = ManagementApproval.opening();

        assertThat(new Season(league).managementApproval()).isEqualTo(opening);
        assertThat(new Season(league, List.of()).managementApproval()).isEqualTo(opening);
        assertThat(new Season(league, List.of(), Absences.none()).managementApproval()).isEqualTo(opening);
        assertThat(new Season(league, List.of(), Absences.none(), Cup.none()).managementApproval())
                .isEqualTo(opening);
        assertThat(new Season(league, List.of(), Absences.none(), Cup.none(), 2, RatingLedger.EMPTY)
                .managementApproval()).isEqualTo(opening);
    }

    @Test
    void aSeasonWithoutUserTeamAndTheStartedOnesHaveTheOpeningApproval() {
        ManagementApproval opening = ManagementApproval.opening();

        assertThat(Season.started(league()).managementApproval()).isEqualTo(opening);
        assertThat(Season.started(league(), 3).managementApproval()).isEqualTo(opening);
    }

    @Test
    void recordingAnApprovalReplacesTheCurrentOne() {
        Season season = new Season(league().withUserTeam("a1"));
        ManagementApproval changed = ManagementApproval.opening().withStreaks(2, 0);

        season.recordManagementApproval(changed);

        assertThat(season.managementApproval()).isEqualTo(changed);
    }

    @Test
    void recordingAnApprovalIsRejectedWithoutUserTeamAndLeavesTheSeasonUnchanged() {
        Season season = new Season(league());
        ManagementApproval changed = ManagementApproval.opening().withStreaks(2, 0);

        assertThatThrownBy(() -> season.recordManagementApproval(changed))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no user team");

        assertThat(season.managementApproval()).isEqualTo(ManagementApproval.opening());
    }

    @Test
    void recordingAMissingApprovalIsRejected() {
        Season season = new Season(league().withUserTeam("a1"));

        assertThatNullPointerException()
                .isThrownBy(() -> season.recordManagementApproval(null))
                .withMessage("season management approval must not be null");

        assertThat(season.managementApproval()).isEqualTo(ManagementApproval.opening());
    }

    @Test
    void startedWithAnApprovalCarriesItAndTheRestIsAsInTheOtherStarted() {
        League league = league();
        ManagementApproval carried = ManagementApproval.opening().withStreaks(0, 3);

        Season given = Season.started(league, 4, carried);
        Season plain = Season.started(league, 4);

        assertThat(given.managementApproval()).isEqualTo(carried);
        assertThat(given.seasonNumber()).isEqualTo(plain.seasonNumber());
        assertThat(given.cup()).isEqualTo(plain.cup());
        assertThat(given.absences()).isEqualTo(plain.absences());
        assertThat(given.ratings()).isEqualTo(plain.ratings());
        assertThat(given.userLineup()).isEqualTo(plain.userLineup());
        assertThat(given.closedRoundCount()).isZero();
    }

    @Test
    void startedWithAnApprovalAcceptsALeagueWithoutUserTeamAndRejectsAMissingApproval() {
        ManagementApproval carried = ManagementApproval.opening().withStreaks(1, 0);
        League league = league();

        assertThat(Season.started(league, 1, carried).managementApproval()).isEqualTo(carried);
        assertThatNullPointerException()
                .isThrownBy(() -> Season.started(league, 1, null))
                .withMessage("season management approval must not be null");
    }

    @Test
    void closingARoundAndACupTurnDoesNotTouchTheApproval() {
        ManagementApproval carried = ManagementApproval.opening().withStreaks(2, 0);
        Season season = Season.started(league().withUserTeam("a1"), 1, carried);

        season.closeRound(resultsOfRound(1));
        assertThat(season.managementApproval()).isEqualTo(carried);

        season.closeCupTurn(homeWinsTurn(1, TEAMS));
        assertThat(season.managementApproval()).isEqualTo(carried);
        assertThat(season.closedRoundCount()).isEqualTo(1);
        assertThat(season.cup().closedTurns()).hasSize(1);
    }

    @Test
    void recordingAnApprovalChangesNothingElseOfTheSeason() {
        Season season = Season.started(league().withUserTeam("a1"));
        season.closeRound(resultsOfRound(1));
        List<List<MatchResult>> rounds = season.closedResults();
        Absences absences = season.absences();
        Cup cup = season.cup();
        RatingLedger ratings = season.ratings();

        season.recordManagementApproval(ManagementApproval.opening().withStreaks(0, 2));

        assertThat(season.closedResults()).isEqualTo(rounds);
        assertThat(season.absences()).isEqualTo(absences);
        assertThat(season.cup()).isEqualTo(cup);
        assertThat(season.ratings()).isEqualTo(ratings);
        assertThat(season.userLineup()).isEmpty();
        assertThat(season.pendingCupTurn()).isPresent();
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
