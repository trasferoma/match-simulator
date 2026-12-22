package org.tasktelemetry.matchsimulator.league.management.morale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.CHARLIE;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.DELTA;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementApprovalUpdater;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.ManagementSeasons;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;

class MoraleUpdaterTest {

    private static final int OPENING_TENTHS = MoraleProfile.defaults().openingTenths();
    private static final int ROUNDS_BEFORE_THE_CUP_FINAL = 5;
    private static final int ROUNDS_BEFORE_THE_FIRST_CUP_TURN = 2;

    private final MoraleUpdater moraleUpdater = MoraleUpdater.standard();
    private final ManagementApprovalUpdater approvalUpdater = ManagementApprovalUpdater.standard();
    private final List<String> alphaFirst = List.of(ALPHA, BRAVO, CHARLIE, DELTA);

    @ParameterizedTest
    @CsvSource({"1,0", "0,0", "0,1", "3,0"})
    void aRoundChangesTheMoraleOfTheSumOfTheDeltasTheRulesGiveTheTeam(int alphaGoals, int bravoGoals) {
        Season forTheApproval = firstRoundOf(ManagementSeasons.singleSeriesLeague(ALPHA), alphaGoals, bravoGoals);
        Season forTheMorale = firstRoundOf(ManagementSeasons.singleSeriesLeagueWithoutUser(), alphaGoals,
                bravoGoals);
        ManagementApproval approval = approvalUpdater.afterRound(forTheApproval);
        int expectedTenths = OPENING_TENTHS + totalOf(approval.lastClosingChanges());

        LeagueMorale morale = moraleUpdater.afterRound(forTheMorale);

        assertThat(morale.moraleOf(ALPHA).valueTenths()).isEqualTo(expectedTenths);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ALPHA)
    void aRoundRecordsEveryTeamThatPlayedWithOrWithoutTheUserTeam(String userTeam) {
        Season season = ManagementSeasons.afterRounds(leagueOf(userTeam), 1, alphaFirst);

        LeagueMorale morale = moraleUpdater.afterRound(season);

        assertThat(morale.teams()).containsOnlyKeys(ALPHA, BRAVO, CHARLIE, DELTA);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ALPHA)
    void aCupTurnRecordsTheTeamsThatPlayedAndLeavesTheOnesPassedThroughAtTheOpening(String userTeam) {
        CupTurnResult semifinals = ManagementSeasons.semifinalsWithByes(BRAVO, List.of(ALPHA, DELTA));
        Season season = ManagementSeasons.afterRoundsAndCupTurns(leagueOf(userTeam),
                ROUNDS_BEFORE_THE_FIRST_CUP_TURN, alphaFirst, List.of(semifinals));

        LeagueMorale morale = moraleUpdater.afterCupTurn(season);

        assertThat(morale.teams()).containsOnlyKeys(BRAVO, CHARLIE);
        assertThat(morale.moraleOf(ALPHA)).isEqualTo(TeamMorale.opening());
    }

    @Test
    void theWinnerOfTheCupFinalGetsTheCupMilestoneEvenWhenItIsNotTheUserTeam() {
        List<ApprovalChange> changes = approvalChangesAfterTheCupFinalOf(ALPHA);

        LeagueMorale morale = moraleAfterTheCupFinalWithoutUser();

        assertThat(changes).extracting(ApprovalChange::reason).contains(ApprovalReason.CUP_WON);
        assertThat(morale.moraleOf(ALPHA).valueTenths()).isEqualTo(OPENING_TENTHS + totalOf(changes));
    }

    @Test
    void theLoserOfTheCupFinalGetsTheSameChangesTheRulesGiveItEvenWhenItIsNotTheUserTeam() {
        List<ApprovalChange> changes = approvalChangesAfterTheCupFinalOf(BRAVO);

        LeagueMorale morale = moraleAfterTheCupFinalWithoutUser();

        assertThat(morale.moraleOf(BRAVO).valueTenths()).isEqualTo(OPENING_TENTHS + totalOf(changes));
    }

    @Test
    void aStreakBelongsOnlyToTheTeamThatEarnedIt() {
        League league = ManagementSeasons.singleSeriesLeagueWithoutUser();
        Season withoutStreaks = ManagementSeasons.afterRounds(league, 1, alphaFirst);
        Season withStreaks = ManagementSeasons.afterRounds(league, 1, alphaFirst);
        LeagueMorale runningStreaks = LeagueMorale.neutral()
                .with(ALPHA, new TeamMorale(OPENING_TENTHS, 3, 0))
                .with(CHARLIE, new TeamMorale(OPENING_TENTHS, 2, 0));
        withStreaks.recordMorale(runningStreaks);
        int bonusTenths = ManagementProfile.defaults().streak().winBonusTenths();

        LeagueMorale reference = moraleUpdater.afterRound(withoutStreaks);
        LeagueMorale actual = moraleUpdater.afterRound(withStreaks);

        int alphaReferenceTenths = reference.moraleOf(ALPHA).valueTenths();
        int charlieReferenceTenths = reference.moraleOf(CHARLIE).valueTenths();
        assertThat(actual.moraleOf(ALPHA)).isEqualTo(new TeamMorale(alphaReferenceTenths + bonusTenths, 0, 0));
        assertThat(actual.moraleOf(CHARLIE)).isEqualTo(new TeamMorale(charlieReferenceTenths, 3, 0));
    }

    private List<ApprovalChange> approvalChangesAfterTheCupFinalOf(String userTeam) {
        League league = ManagementSeasons.singleSeriesLeague(userTeam);
        Season season = cupFinalSeason(league);
        ManagementApproval approval = approvalUpdater.afterCupTurn(season);
        return approval.lastClosingChanges();
    }

    private LeagueMorale moraleAfterTheCupFinalWithoutUser() {
        League league = ManagementSeasons.singleSeriesLeagueWithoutUser();
        Season season = cupFinalSeason(league);
        return moraleUpdater.afterCupTurn(season);
    }

    private Season cupFinalSeason(League league) {
        CupTurnResult semifinals = ManagementSeasons.semifinals(ALPHA, BRAVO);
        CupTurnResult cupFinal = ManagementSeasons.cupFinal(ALPHA, BRAVO, ALPHA);
        return ManagementSeasons.afterRoundsAndCupTurns(league, ROUNDS_BEFORE_THE_CUP_FINAL, alphaFirst,
                List.of(semifinals, cupFinal));
    }

    private Season firstRoundOf(League league, int alphaGoals, int bravoGoals) {
        MatchResult alphaBravo = new MatchResult(1, ALPHA, BRAVO, alphaGoals, bravoGoals);
        MatchResult charlieDelta = new MatchResult(1, CHARLIE, DELTA, 0, 0);
        List<List<MatchResult>> rounds = List.of(List.of(alphaBravo, charlieDelta));
        return new Season(league, rounds);
    }

    private League leagueOf(String userTeam) {
        if (userTeam == null) {
            return ManagementSeasons.singleSeriesLeagueWithoutUser();
        }
        return ManagementSeasons.singleSeriesLeague(userTeam);
    }

    private int totalOf(List<ApprovalChange> changes) {
        return changes.stream()
                .mapToInt(ApprovalChange::deltaTenths)
                .sum();
    }
}
