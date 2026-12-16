package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.CHARLIE;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.DELTA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ECHO;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ROUNDS_OF_THE_SEASON;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.league.transition.MovementPlanner;
import org.tasktelemetry.matchsimulator.league.transition.MovementProfile;

class ManagementApprovalUpdaterTest {

    private static final int EARLY_JUDGING_ROUNDS = 1;
    private static final int STREAK_OF_TWO = 2;
    private static final int DEFAULT_STREAK = 4;
    private static final int DEFAULT_DROP_LIMIT = 100;
    private static final int DEFAULT_RECENT_CHANGES_KEPT = 6;
    private static final int RELEGATION_TENTHS = -75;
    private static final int PROMOTION_TENTHS = 60;
    private static final int CUP_WON_TENTHS = 73;
    private static final int CUP_FINAL_REACHED_TENTHS = 33;
    private static final int CUP_TARGET_ON_TENTHS = 2;
    private static final int CUP_TARGET_BELOW_TENTHS = -30;

    private final List<String> alphaFirst = List.of(ALPHA, BRAVO, CHARLIE, DELTA);
    private final List<String> alphaLast = List.of(BRAVO, CHARLIE, DELTA, ALPHA);

    @Test
    void aWideWinAgainstTheLeaderAndAHeavyLossAgainstTheLastTeamBothCombineTheirChanges() {
        List<String> ranking = ManagementSeasons.twoSeriesTableInRatingOrder().subList(0, 6);
        String leader = ranking.getFirst();
        String last = ranking.getLast();
        Season resultForUnderdog = wideWinForTheBottomTeam(ranking, last);
        Season resultForFavorite = wideWinForTheBottomTeam(ranking, leader);
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();

        ManagementApproval underdogApproval = updater.afterRound(resultForUnderdog);
        ManagementApproval favoriteApproval = updater.afterRound(resultForFavorite);

        assertThat(underdogApproval.lastClosingChanges()).containsSubsequence(
                new ApprovalChange(ApprovalReason.WIDE_WIN, 20, List.of("3")),
                new ApprovalChange(ApprovalReason.WIN_AGAINST_HIGHER_RANKED_OPPONENT, 20, List.of(leader, "5")));
        assertThat(favoriteApproval.lastClosingChanges()).containsSubsequence(
                new ApprovalChange(ApprovalReason.HEAVY_LOSS, -20, List.of("3")),
                new ApprovalChange(ApprovalReason.LOSS_AGAINST_LOWER_RANKED_OPPONENT, -20, List.of(last, "5")));
    }

    @Test
    void aNegativeBalanceOnTheFifthRoundAddsTheFinancesChangeAfterTheOthersOutsideTheDropLimit() {
        Season withoutEconomy = FinancesSeasons.afterRoundsWithoutEconomy(5);
        Season negative = FinancesSeasons.afterRoundsWithBalance(5, -1);
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();

        ManagementApproval reference = updater.afterRound(withoutEconomy);
        ManagementApproval actual = updater.afterRound(negative);

        List<ApprovalChange> actualChanges = actual.lastClosingChanges();
        List<ApprovalChange> otherChanges = actualChanges.subList(0, actualChanges.size() - 1);
        ApprovalChange financesChange = actualChanges.getLast();
        assertThat(otherChanges).isEqualTo(reference.lastClosingChanges());
        assertThat(financesChange.reason()).isEqualTo(ApprovalReason.FINANCES_NEGATIVE);
        assertThat(financesChange.deltaTenths()).isEqualTo(-80);
        assertThat(actual.valueTenths()).isEqualTo(reference.valueTenths() - 80);
        assertThat(actual.lastClosingAppliedTenths()).isEqualTo(reference.lastClosingAppliedTenths() - 80);
    }

    @Test
    void theFinancesChangeIsNotHeldBackByATightDropLimitOfTheClosing() {
        int tightDropLimit = 10;
        ManagementApprovalUpdater updater = updaterWith(profileWith(tightDropLimit, DEFAULT_RECENT_CHANGES_KEPT,
                DEFAULT_STREAK));
        Season withoutEconomy = FinancesSeasons.afterRoundsWithoutEconomy(5);
        Season negative = FinancesSeasons.afterRoundsWithBalance(5, -1);

        ManagementApproval reference = updater.afterRound(withoutEconomy);
        ManagementApproval actual = updater.afterRound(negative);

        assertThat(actual.valueTenths()).isEqualTo(reference.valueTenths() - 80);
        assertThat(actual.lastClosingAppliedTenths()).isEqualTo(reference.lastClosingAppliedTenths() - 80);
    }

    @Test
    void aHealthyBalanceOrARoundOutOfTheRhythmLeavesTheApprovalAsWithoutTheEconomy() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        ManagementApproval referenceOnFifth = updater.afterRound(FinancesSeasons.afterRoundsWithoutEconomy(5));
        ManagementApproval referenceOnFourth = updater.afterRound(FinancesSeasons.afterRoundsWithoutEconomy(4));

        ManagementApproval healthy = updater.afterRound(FinancesSeasons.afterRoundsWithBalance(5, 100_000));
        ManagementApproval offRhythm = updater.afterRound(FinancesSeasons.afterRoundsWithBalance(4, -1));

        assertThat(healthy).isEqualTo(referenceOnFifth);
        assertThat(offRhythm).isEqualTo(referenceOnFourth);
    }

    @Test
    void actualGoalsAffectTheCupFinalButShootoutGoalsDoNotCountTowardsTheMargin() {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        CupTurnResult semifinals = ManagementSeasons.semifinals(ALPHA, BRAVO);
        CupTie wideWin = new CupTie(BRAVO, ALPHA, 1, 4, 0, 0, ALPHA, CupDecision.FULL_TIME);
        CupTie shootoutWin = new CupTie(BRAVO, ALPHA, 0, 0, 0, 3, ALPHA, CupDecision.PENALTIES);
        CupTurnResult wideFinal = new CupTurnResult(2, List.of(wideWin), List.of());
        CupTurnResult tiedFinal = new CupTurnResult(2, List.of(shootoutWin), List.of());
        ManagementApproval opening = ManagementApproval.opening();
        Season wide = cupSeason(league, 5, List.of(semifinals, wideFinal), opening);
        Season tied = cupSeason(league, 5, List.of(semifinals, tiedFinal), opening);
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();

        ManagementApproval wideApproval = updater.afterCupTurn(wide);
        ManagementApproval tiedApproval = updater.afterCupTurn(tied);

        assertThat(wideApproval.lastClosingChanges())
                .contains(new ApprovalChange(ApprovalReason.WIDE_WIN, 20, List.of("3")));
        assertThat(tiedApproval.lastClosingChanges()).extracting(ApprovalChange::reason)
                .doesNotContain(ApprovalReason.WIDE_WIN, ApprovalReason.HEAVY_LOSS);
    }

    @Test
    void cupUpsetsUseTheStandingsOnlyAfterFiveRoundsAndWithinTheSameGroup() {
        List<String> allTeams = ManagementSeasons.twoSeriesTableInRatingOrder();
        List<String> ranking = allTeams.subList(0, 6);
        String leader = ranking.getFirst();
        String underdog = ranking.getLast();
        League sameGroup = rankedSingleGroup(ranking, underdog);
        CupTie upset = new CupTie(leader, underdog, 0, 1, 0, 0, underdog, CupDecision.FULL_TIME);
        Season afterFive = withFirstCupTurn(sameGroup, ranking, upset, 5);
        Season afterFour = withFirstCupTurn(sameGroup, ranking, upset, 4);
        League differentGroups = ManagementSeasons.twoSeriesLeague(underdog);
        Season intergroup = withFirstCupTurn(differentGroups, allTeams, upset, 5);
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();

        assertThat(updater.afterCupTurn(afterFive).lastClosingChanges())
                .contains(new ApprovalChange(ApprovalReason.WIN_AGAINST_HIGHER_RANKED_OPPONENT, 20,
                        List.of(leader, "5")));
        assertThat(updater.afterCupTurn(afterFour).lastClosingChanges()).extracting(ApprovalChange::reason)
                .doesNotContain(ApprovalReason.WIN_AGAINST_HIGHER_RANKED_OPPONENT);
        assertThat(updater.afterCupTurn(intergroup).lastClosingChanges()).extracting(ApprovalChange::reason)
                .doesNotContain(ApprovalReason.WIN_AGAINST_HIGHER_RANKED_OPPONENT);
    }

    @Test
    void seasonClosingRaisesApprovalAccordingToTheObjectivesReached() {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ManagementApproval low = new ManagementApproval(30, 0, 0, 0, List.of(), List.of());
        CupTurnResult semifinals = ManagementSeasons.semifinals(ALPHA, BRAVO);
        CupTurnResult wonFinal = ManagementSeasons.cupFinal(ALPHA, BRAVO, ALPHA);
        CupTurnResult lostFinal = ManagementSeasons.cupFinal(ALPHA, BRAVO, BRAVO);
        Season noCup = roundsSeason(league, ROUNDS_OF_THE_SEASON, alphaFirst, low);
        Season bothObjectives = cupSeason(league, ROUNDS_OF_THE_SEASON, List.of(semifinals, wonFinal), low);
        Season onlyLeagueObjective = cupSeason(league, ROUNDS_OF_THE_SEASON, List.of(semifinals, lostFinal), low);
        Season onlyCupObjective = ManagementSeasons.afterRoundsAndCupTurns(league, ROUNDS_OF_THE_SEASON,
                alphaLast, List.of(semifinals, wonFinal));
        onlyCupObjective.recordManagementApproval(low);
        Season beforeSeasonEnd = roundsSeason(league, ROUNDS_OF_THE_SEASON - 1, alphaFirst, low);
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();

        assertThat(updater.afterRound(noCup).valueTenths()).isEqualTo(450);
        assertThat(updater.afterRound(bothObjectives).valueTenths()).isEqualTo(450);
        ManagementApproval leagueObjectiveApproval = updater.afterRound(onlyLeagueObjective);
        assertThat(leagueObjectiveApproval.valueTenths()).isEqualTo(250);
        assertThat(leagueObjectiveApproval.lastClosingChanges().getLast().reason())
                .isEqualTo(ApprovalReason.SEASON_OBJECTIVES_FLOOR);
        assertThat(updater.afterRound(onlyCupObjective).valueTenths()).isLessThan(250);
        assertThat(updater.afterRound(beforeSeasonEnd).valueTenths()).isLessThan(250);
    }

    @Test
    void theObjectiveIncreaseUsesOnlyTheRemainingRoomOnTheApprovalScale() {
        ManagementProfile defaults = ManagementProfile.defaults();
        ApprovalScaleProfile scale = new ApprovalScaleProfile(300, 0, 400, 100,
                List.of(80, 160, 240, 320), 6, 350);
        ManagementProfile profile = new ManagementProfile(scale, defaults.matchImpact(), defaults.standingsImpact(),
                defaults.streak(), defaults.milestones());
        ManagementApprovalUpdater updater = updaterWith(profile);
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ManagementApproval starting = ManagementApproval.opening(profile);
        Season season = roundsSeason(league, ROUNDS_OF_THE_SEASON, alphaFirst, starting);

        ManagementApproval approval = updater.afterRound(season);

        assertThat(approval.valueTenths()).isEqualTo(400);
        assertThat(approval.lastClosingChanges().getLast().reason())
                .isEqualTo(ApprovalReason.SEASON_OBJECTIVES_FLOOR);
        assertThat(totalOf(approval.lastClosingChanges())).isEqualTo(approval.lastClosingAppliedTenths());
    }

    @Test
    void afterARoundItGathersMatchStreakAndStandingsAndKeepsThemAllWithTheTotal() {
        ManagementApprovalUpdater updater = updaterWith(profileWith(DEFAULT_DROP_LIMIT,
                DEFAULT_RECENT_CHANGES_KEPT, STREAK_OF_TWO));
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ManagementApproval oneWinInARow = ManagementApproval.opening().withStreaks(1, 0);
        Season season = roundsSeason(league, 2, alphaFirst, oneWinInARow);

        ManagementApproval approval = updater.afterRound(season);

        List<ApprovalChange> changes = approval.lastClosingChanges();
        assertThat(changes).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.MATCH_WON, ApprovalReason.WIN_STREAK,
                        ApprovalReason.STANDINGS_ON_TARGET);
        assertThat(changes.get(0).deltaTenths()).isPositive();
        assertThat(changes.get(1)).isEqualTo(new ApprovalChange(ApprovalReason.WIN_STREAK, 30, List.of("2")));
        assertThat(changes.get(2)).isEqualTo(new ApprovalChange(ApprovalReason.STANDINGS_ON_TARGET, 3,
                List.of("1", "2")));
        int total = totalOf(changes);
        assertThat(approval.lastClosingAppliedTenths()).isEqualTo(total);
        assertThat(approval.valueTenths()).isEqualTo(500 + total);
        assertThat(approval.winningStreak()).isZero();
        assertThat(approval.losingStreak()).isZero();
    }

    @Test
    void aDropBeyondTheLimitIsCutButTheTotalKeptIsTheAppliedOne() {
        int dropLimit = 20;
        ManagementApprovalUpdater updater = updaterWith(profileWith(dropLimit, DEFAULT_RECENT_CHANGES_KEPT,
                STREAK_OF_TWO));
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ManagementApproval oneLossInARow = ManagementApproval.opening().withStreaks(0, 1);
        Season season = roundsSeason(league, 2, alphaLast, oneLossInARow);

        ManagementApproval approval = updater.afterRound(season);

        List<ApprovalChange> changes = approval.lastClosingChanges();
        assertThat(changes).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.MATCH_LOST, ApprovalReason.LOSS_STREAK,
                        ApprovalReason.STANDINGS_BELOW_TARGET);
        assertThat(totalOf(changes)).isLessThan(-dropLimit);
        assertThat(approval.lastClosingAppliedTenths()).isEqualTo(-dropLimit);
        assertThat(approval.valueTenths()).isEqualTo(500 - dropLimit);
    }

    @Test
    void theNextClosingMovesThePreviousOnesAmongTheEarlierChanges() {
        ManagementApprovalUpdater updater = updaterWith(profileWith(DEFAULT_DROP_LIMIT,
                DEFAULT_RECENT_CHANGES_KEPT, STREAK_OF_TWO));

        List<ManagementApproval> closings = threeClosingsOfAlphaWinning(updater);

        ManagementApproval first = closings.get(0);
        ManagementApproval second = closings.get(1);
        ManagementApproval third = closings.get(2);
        assertThat(third.recentChanges()).containsExactlyElementsOf(
                concat(first.lastClosingChanges(), second.lastClosingChanges()));
        assertThat(third.lastClosingChanges()).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.MATCH_WON, ApprovalReason.STANDINGS_ON_TARGET);
    }

    @Test
    void theEarlierChangesAreCutToTheConfiguredNumber() {
        ManagementApprovalUpdater updater = updaterWith(profileWith(DEFAULT_DROP_LIMIT, 1, STREAK_OF_TWO));

        List<ManagementApproval> closings = threeClosingsOfAlphaWinning(updater);

        ManagementApproval second = closings.get(1);
        ManagementApproval third = closings.get(2);
        ApprovalChange lastOfTheSecond = second.lastClosingChanges().getLast();
        assertThat(third.recentChanges()).containsExactly(lastOfTheSecond);
    }

    @Test
    void afterTheLastRoundAPromotionIsAddedOnceAndWithoutLimit() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.twoSeriesLeague(ECHO);
        Season season = roundsSeason(league, ROUNDS_OF_THE_SEASON, ManagementSeasons.twoSeriesTableInRatingOrder(),
                ManagementApproval.opening());

        ManagementApproval approval = updater.afterRound(season);

        List<ApprovalChange> changes = approval.lastClosingChanges();
        ApprovalChange promotion = new ApprovalChange(ApprovalReason.PROMOTION, PROMOTION_TENTHS, List.of("A"));
        assertThat(changes.getLast()).isEqualTo(promotion);
        assertThat(changes).filteredOn(change -> change.reason() == ApprovalReason.PROMOTION).hasSize(1);
        int total = totalOf(changes);
        assertThat(approval.lastClosingAppliedTenths()).isEqualTo(total);
        assertThat(approval.valueTenths()).isEqualTo(500 + total);
    }

    @Test
    void afterTheLastRoundARelegationIsNotHeldBackByTheDropLimit() {
        int dropLimit = 1;
        ManagementApprovalUpdater updater = updaterWith(profileWith(dropLimit, DEFAULT_RECENT_CHANGES_KEPT,
                DEFAULT_STREAK));
        League league = ManagementSeasons.twoSeriesLeague(DELTA);
        ManagementApproval starting = new ManagementApproval(700, 0, 0, 0, List.of(), List.of());
        Season season = roundsSeason(league, ROUNDS_OF_THE_SEASON, ManagementSeasons.twoSeriesTableInRatingOrder(),
                starting);

        ManagementApproval approval = updater.afterRound(season);

        List<ApprovalChange> changes = approval.lastClosingChanges();
        ApprovalChange relegation = new ApprovalChange(ApprovalReason.RELEGATION, RELEGATION_TENTHS, List.of("B"));
        assertThat(changes.getLast()).isEqualTo(relegation);
        List<ApprovalChange> roundChanges = changes.subList(0, changes.size() - 1);
        assertThat(totalOf(roundChanges)).isLessThan(-dropLimit);
        int expectedApplied = -dropLimit + RELEGATION_TENTHS;
        assertThat(approval.lastClosingAppliedTenths()).isEqualTo(expectedApplied);
        assertThat(approval.valueTenths()).isEqualTo(starting.valueTenths() + expectedApplied);
    }

    @Test
    void afterTheLastRoundATeamThatStaysGetsNeitherPromotionNorRelegation() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.twoSeriesLeague(BRAVO);
        Season season = roundsSeason(league, ROUNDS_OF_THE_SEASON, ManagementSeasons.twoSeriesTableInRatingOrder(),
                ManagementApproval.opening());

        ManagementApproval approval = updater.afterRound(season);

        assertThat(approval.lastClosingChanges()).extracting(ApprovalChange::reason)
                .doesNotContain(ApprovalReason.PROMOTION, ApprovalReason.RELEGATION);
    }

    @Test
    void aLeagueOfASingleSeriesHasNeitherPromotionNorRelegation() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(DELTA);
        Season season = roundsSeason(league, ROUNDS_OF_THE_SEASON, alphaFirst, ManagementApproval.opening());

        ManagementApproval approval = updater.afterRound(season);

        assertThat(approval.lastClosingChanges()).extracting(ApprovalChange::reason)
                .doesNotContain(ApprovalReason.PROMOTION, ApprovalReason.RELEGATION);
    }

    @Test
    void aSeriesWithMoreThanOneGroupHasNoMovementsSoNoPromotionNorRelegation() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.oneSeriesOfTwoGroupsLeague(DELTA);
        Season season = roundsSeason(league, ROUNDS_OF_THE_SEASON, ManagementSeasons.twoSeriesTableInRatingOrder(),
                ManagementApproval.opening());

        ManagementApproval approval = updater.afterRound(season);

        assertThat(approval.lastClosingChanges()).extracting(ApprovalChange::reason)
                .doesNotContain(ApprovalReason.PROMOTION, ApprovalReason.RELEGATION);
    }

    @Test
    void aWonSemifinalGivesTheMatchTheFinalReachedAndTheStreak() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ManagementApproval threeWinsInARow = ManagementApproval.opening().withStreaks(DEFAULT_STREAK - 1, 0);
        Season season = cupSeason(league, 2, List.of(ManagementSeasons.semifinals(ALPHA, BRAVO)),
                threeWinsInARow);

        ManagementApproval approval = updater.afterCupTurn(season);

        List<ApprovalChange> changes = approval.lastClosingChanges();
        assertThat(changes).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.CUP_TIE_WON, ApprovalReason.CUP_FINAL_REACHED,
                        ApprovalReason.WIN_STREAK);
        assertThat(changes.get(0).deltaTenths()).isPositive();
        assertThat(changes.get(1).deltaTenths()).isEqualTo(CUP_FINAL_REACHED_TENTHS);
        assertThat(changes.get(2).deltaTenths()).isEqualTo(30);
        assertThat(approval.lastClosingAppliedTenths()).isEqualTo(totalOf(changes));
        assertThat(approval.winningStreak()).isZero();
    }

    @Test
    void aWonFinalGivesTheCupWonAndTheCupObjectiveWithNoMatchChange() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        List<CupTurnResult> turns = List.of(ManagementSeasons.semifinals(ALPHA, BRAVO),
                ManagementSeasons.cupFinal(ALPHA, BRAVO, ALPHA));
        Season season = cupSeason(league, 5, turns, ManagementApproval.opening());

        ManagementApproval approval = updater.afterCupTurn(season);

        ApprovalChange cupWon = new ApprovalChange(ApprovalReason.CUP_WON, CUP_WON_TENTHS, List.of());
        ApprovalChange inLine = new ApprovalChange(ApprovalReason.CUP_TARGET_ON, CUP_TARGET_ON_TENTHS,
                List.of("1", "1"));
        assertThat(approval.lastClosingChanges()).containsExactly(cupWon, inLine);
        assertThat(approval.lastClosingAppliedTenths()).isEqualTo(CUP_WON_TENTHS + CUP_TARGET_ON_TENTHS);
        assertThat(approval.valueTenths()).isEqualTo(500 + CUP_WON_TENTHS + CUP_TARGET_ON_TENTHS);
        assertThat(approval.winningStreak()).isEqualTo(1);
    }

    @Test
    void aLostFinalGivesOnlyTheCupObjectiveBelowAndStillCountsForTheStreak() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        List<CupTurnResult> turns = List.of(ManagementSeasons.semifinals(ALPHA, BRAVO),
                ManagementSeasons.cupFinal(ALPHA, BRAVO, BRAVO));
        Season season = cupSeason(league, 5, turns, ManagementApproval.opening());

        ManagementApproval approval = updater.afterCupTurn(season);

        ApprovalChange below = new ApprovalChange(ApprovalReason.CUP_TARGET_BELOW, CUP_TARGET_BELOW_TENTHS,
                List.of("2", "1"));
        assertThat(approval.lastClosingChanges()).containsExactly(below);
        assertThat(approval.lastClosingAppliedTenths()).isEqualTo(CUP_TARGET_BELOW_TENTHS);
        assertThat(approval.valueTenths()).isEqualTo(500 + CUP_TARGET_BELOW_TENTHS);
        assertThat(approval.losingStreak()).isEqualTo(1);
    }

    @Test
    void aLostFinalGivesTheCupObjectiveBelowFollowedByTheStreak() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ManagementApproval threeLossesInARow = ManagementApproval.opening().withStreaks(0, DEFAULT_STREAK - 1);
        List<CupTurnResult> turns = List.of(ManagementSeasons.semifinals(ALPHA, BRAVO),
                ManagementSeasons.cupFinal(ALPHA, BRAVO, BRAVO));
        Season season = cupSeason(league, 5, turns, threeLossesInARow);

        ManagementApproval approval = updater.afterCupTurn(season);

        assertThat(approval.lastClosingChanges()).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.CUP_TARGET_BELOW, ApprovalReason.LOSS_STREAK);
    }

    @Test
    void theCupObjectiveComesAfterTheMilestoneAndBeforeTheStreak() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ManagementApproval threeWinsInARow = ManagementApproval.opening().withStreaks(DEFAULT_STREAK - 1, 0);
        List<CupTurnResult> turns = List.of(ManagementSeasons.semifinals(ALPHA, BRAVO),
                ManagementSeasons.cupFinal(ALPHA, BRAVO, ALPHA));
        Season season = cupSeason(league, 5, turns, threeWinsInARow);

        ManagementApproval approval = updater.afterCupTurn(season);

        assertThat(approval.lastClosingChanges()).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.CUP_WON, ApprovalReason.CUP_TARGET_ON, ApprovalReason.WIN_STREAK);
    }

    @Test
    void theCupObjectiveComesAfterTheMatchChangeAndBeforeTheStreak() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ManagementApproval threeLossesInARow = ManagementApproval.opening().withStreaks(0, DEFAULT_STREAK - 1);
        Season season = cupSeason(league, 2, List.of(ManagementSeasons.semifinals(DELTA, BRAVO)),
                threeLossesInARow);

        ManagementApproval approval = updater.afterCupTurn(season);

        assertThat(approval.lastClosingChanges()).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.CUP_TIE_LOST, ApprovalReason.CUP_TARGET_BELOW,
                        ApprovalReason.LOSS_STREAK);
    }

    @Test
    void theDropLimitAppliesToTheTotalOfTheClosingIncludingTheCupObjective() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season season = cupSeason(league, 2, List.of(ManagementSeasons.semifinals(DELTA, BRAVO)),
                ManagementApproval.opening());

        ManagementApproval approval = updater.afterCupTurn(season);

        List<ApprovalChange> changes = approval.lastClosingChanges();
        assertThat(totalOf(changes)).isLessThan(-DEFAULT_DROP_LIMIT);
        assertThat(approval.lastClosingAppliedTenths()).isEqualTo(-DEFAULT_DROP_LIMIT);
        assertThat(approval.valueTenths()).isEqualTo(500 - DEFAULT_DROP_LIMIT);
    }

    @Test
    void aLostCupTieGivesTheMatchChangeWithTheOpponent() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season season = cupSeason(league, 2, List.of(ManagementSeasons.semifinals(DELTA, BRAVO)),
                ManagementApproval.opening());

        ManagementApproval approval = updater.afterCupTurn(season);

        List<ApprovalChange> changes = approval.lastClosingChanges();
        assertThat(changes).hasSize(2);
        assertThat(changes.getFirst().reason()).isEqualTo(ApprovalReason.CUP_TIE_LOST);
        assertThat(changes.getFirst().arguments()).containsExactly(DELTA);
        assertThat(changes.getLast().reason()).isEqualTo(ApprovalReason.CUP_TARGET_BELOW);
        assertThat(approval.losingStreak()).isEqualTo(1);
    }

    @Test
    void aTeamThatPassesTheTurnWithoutPlayingLeavesTheApprovalUnchanged() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ManagementApproval twoWinsInARow = ManagementApproval.opening().withStreaks(2, 0);
        CupTurnResult turnWithByes = ManagementSeasons.semifinalsWithByes(BRAVO, List.of(ALPHA, DELTA));
        Season season = cupSeason(league, 2, List.of(turnWithByes), twoWinsInARow);

        ManagementApproval approval = updater.afterCupTurn(season);

        assertThat(approval).isEqualTo(twoWinsInARow);
    }

    @Test
    void aTeamAlreadyEliminatedLeavesTheApprovalUnchanged() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ManagementApproval oneLossInARow = ManagementApproval.opening().withStreaks(0, 1);
        List<CupTurnResult> turns = List.of(ManagementSeasons.semifinals(DELTA, BRAVO),
                ManagementSeasons.cupFinal(DELTA, BRAVO, BRAVO));
        Season season = cupSeason(league, 5, turns, oneLossInARow);

        ManagementApproval approval = updater.afterCupTurn(season);

        assertThat(approval).isEqualTo(oneLossInARow);
    }

    @Test
    void theStreakCountsLeagueAndCupInTheOrderTheyWereClosed() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season afterFirstRound = roundsSeason(league, 1, alphaFirst, ManagementApproval.opening());
        ManagementApproval afterOneWin = updater.afterRound(afterFirstRound);
        Season afterSecondRound = roundsSeason(league, 2, alphaFirst, afterOneWin);
        ManagementApproval afterTwoWins = updater.afterRound(afterSecondRound);
        List<CupTurnResult> semifinal = List.of(ManagementSeasons.semifinals(ALPHA, BRAVO));
        Season afterTheSemifinal = cupSeason(league, 2, semifinal, afterTwoWins);

        ManagementApproval afterThreeWins = updater.afterCupTurn(afterTheSemifinal);

        assertThat(afterOneWin.winningStreak()).isEqualTo(1);
        assertThat(afterTwoWins.winningStreak()).isEqualTo(2);
        assertThat(afterThreeWins.winningStreak()).isEqualTo(3);
    }

    @Test
    void aLeagueWithoutAUserTeamIsRejected() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeagueWithoutUser();
        Season afterARound = ManagementSeasons.afterRounds(league, 1, alphaFirst);
        List<CupTurnResult> semifinal = List.of(ManagementSeasons.semifinals(ALPHA, BRAVO));
        Season afterACupTurn = ManagementSeasons.afterRoundsAndCupTurns(league, 2, alphaFirst, semifinal);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> updater.afterRound(afterARound))
                .withMessageContaining("user team");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> updater.afterCupTurn(afterACupTurn))
                .withMessageContaining("user team");
    }

    @Test
    void withoutAClosedRoundOrCupTurnThereIsNothingToUpdateFrom() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season noRound = ManagementSeasons.afterRounds(league, 0, alphaFirst);

        assertThatIllegalStateException().isThrownBy(() -> updater.afterRound(noRound));
        assertThatIllegalStateException().isThrownBy(() -> updater.afterCupTurn(noRound));
    }

    @Test
    void theSameSeasonGivesTheSameApprovalAndIsNotModified() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season season = roundsSeason(league, 2, alphaFirst, ManagementApproval.opening());

        ManagementApproval first = updater.afterRound(season);
        ManagementApproval second = updater.afterRound(season);

        assertThat(first).isEqualTo(second);
        assertThat(season.managementApproval()).isEqualTo(ManagementApproval.opening());
    }

    @Test
    void afterTheLastRoundTheBonusesOfTheBestPlayersFollowThePromotion() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.twoSeriesLeague(ECHO);
        Season season = roundsSeason(league, ROUNDS_OF_THE_SEASON, ManagementSeasons.twoSeriesTableInRatingOrder(),
                ManagementApproval.opening());
        recordLeaders(season, ECHO, "Foxtrot", "Golf");

        ManagementApproval approval = updater.afterRound(season);

        List<ApprovalChange> changes = approval.lastClosingChanges();
        List<ApprovalChange> lastThree = changes.subList(changes.size() - 3, changes.size());
        assertThat(lastThree).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.PROMOTION, ApprovalReason.SCORERS_WINNER,
                        ApprovalReason.GOALKEEPERS_WINNER);
        assertThat(lastThree).extracting(ApprovalChange::deltaTenths).containsExactly(PROMOTION_TENTHS, 20, 20);
        assertThat(approval.lastClosingAppliedTenths()).isEqualTo(totalOf(changes));
    }

    @Test
    void theBonusesOfTheBestPlayersAreNotHeldBackByTheDropLimit() {
        int dropLimit = 1;
        ManagementApprovalUpdater updater = updaterWith(profileWith(dropLimit, DEFAULT_RECENT_CHANGES_KEPT,
                DEFAULT_STREAK));
        League league = ManagementSeasons.twoSeriesLeague(DELTA);
        ManagementApproval starting = new ManagementApproval(700, 0, 0, 0, List.of(), List.of());
        Season season = roundsSeason(league, ROUNDS_OF_THE_SEASON, ManagementSeasons.twoSeriesTableInRatingOrder(),
                starting);
        recordLeaders(season, DELTA, ALPHA, BRAVO);

        ManagementApproval approval = updater.afterRound(season);

        List<ApprovalChange> changes = approval.lastClosingChanges();
        assertThat(changes).extracting(ApprovalChange::reason)
                .contains(ApprovalReason.RELEGATION, ApprovalReason.SCORERS_WINNER,
                        ApprovalReason.GOALKEEPERS_WINNER);
        int expectedApplied = -dropLimit + RELEGATION_TENTHS + 20 + 20;
        assertThat(approval.lastClosingAppliedTenths()).isEqualTo(expectedApplied);
        assertThat(approval.valueTenths()).isEqualTo(starting.valueTenths() + expectedApplied);
    }

    @Test
    void theValueAfterTheBonusesOfTheBestPlayersDoesNotExceedTheScale() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        ManagementApproval nearTheTop = new ManagementApproval(999, 0, 0, 0, List.of(), List.of());
        Season season = roundsSeason(league, ROUNDS_OF_THE_SEASON, alphaFirst, nearTheTop);
        recordLeaders(season, ALPHA, BRAVO, CHARLIE);

        ManagementApproval approval = updater.afterRound(season);

        assertThat(approval.lastClosingChanges()).extracting(ApprovalChange::reason)
                .contains(ApprovalReason.SCORERS_WINNER, ApprovalReason.GOALKEEPERS_WINNER);
        assertThat(approval.valueTenths()).isEqualTo(1000);
        assertThat(approval.lastClosingAppliedTenths()).isEqualTo(1000 - 999);
    }

    @Test
    void theBonusesOfTheBestPlayersAreAlsoGivenWhenTheSeriesHasMoreThanOneGroup() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.oneSeriesOfTwoGroupsLeague(DELTA);
        Season season = roundsSeason(league, ROUNDS_OF_THE_SEASON, ManagementSeasons.twoSeriesTableInRatingOrder(),
                ManagementApproval.opening());
        recordLeaders(season, DELTA, ALPHA, BRAVO);

        ManagementApproval approval = updater.afterRound(season);

        List<ApprovalChange> changes = approval.lastClosingChanges();
        assertThat(changes.subList(changes.size() - 2, changes.size())).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.SCORERS_WINNER, ApprovalReason.GOALKEEPERS_WINNER);
    }

    @Test
    void whileTheSeasonIsRunningThereAreNoBonusesOfTheBestPlayers() {
        ManagementApprovalUpdater updater = ManagementApprovalUpdater.standard();
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season season = roundsSeason(league, ROUNDS_OF_THE_SEASON - 1, alphaFirst, ManagementApproval.opening());
        recordLeaders(season, ALPHA, BRAVO, CHARLIE);

        ManagementApproval approval = updater.afterRound(season);

        assertThat(approval.lastClosingChanges()).extracting(ApprovalChange::reason)
                .doesNotContain(ApprovalReason.SCORERS_WINNER, ApprovalReason.SCORERS_PODIUM,
                        ApprovalReason.GOALKEEPERS_WINNER, ApprovalReason.GOALKEEPERS_PODIUM);
    }

    @Test
    void theBestPlayersCollaboratorsAreRequired() {
        ManagementProfile profile = ManagementProfile.defaults();
        MatchApprovalRule matchRule = matchRuleOf(profile);
        StandingsApprovalRule standingsRule = standingsRuleOf(profile);
        StreakApprovalRule streakRule = new StreakApprovalRule(profile.streak());
        MilestoneApprovalRule milestoneRule = milestoneRuleOf(profile);
        MovementPlanner planner = new MovementPlanner();
        PodiumSelector selector = PodiumSelector.standard();
        LeadersApprovalRule leadersRule = new LeadersApprovalRule(profile.leadersImpact());

        assertThatNullPointerException().isThrownBy(() -> new ManagementApprovalUpdater(profile, matchRule,
                standingsRule, streakRule, milestoneRule, planner, null, leadersRule));
        assertThatNullPointerException().isThrownBy(() -> new ManagementApprovalUpdater(profile, matchRule,
                standingsRule, streakRule, milestoneRule, planner, selector, null));
    }

    private void recordLeaders(Season season, String best, String second, String third) {
        Map<PlayerId, SeasonTally> entries = new TreeMap<>();
        entries.put(season.league().idOf(best, best + " goalkeeper"), new SeasonTally(6, 540, 8, 540, 3));
        entries.put(season.league().idOf(second, second + " goalkeeper"), new SeasonTally(6, 540, 5, 540, 9));
        entries.put(season.league().idOf(third, third + " goalkeeper"), new SeasonTally(6, 540, 2, 540, 12));
        season.recordTallies(TallyLedger.of(entries));
    }

    @Test
    void theCollaboratorsAreRequired() {
        ManagementProfile profile = ManagementProfile.defaults();
        MatchApprovalRule matchRule = matchRuleOf(profile);
        StandingsApprovalRule standingsRule = standingsRuleOf(profile);
        StreakApprovalRule streakRule = new StreakApprovalRule(profile.streak());
        MilestoneApprovalRule milestoneRule = milestoneRuleOf(profile);
        MovementPlanner planner = new MovementPlanner();

        assertThatNullPointerException().isThrownBy(() -> new ManagementApprovalUpdater(profile, null,
                standingsRule, streakRule, milestoneRule, planner));
        assertThatNullPointerException().isThrownBy(() -> ManagementApprovalUpdater.standard().afterRound(null));
    }

    private List<ManagementApproval> threeClosingsOfAlphaWinning(ManagementApprovalUpdater updater) {
        League league = ManagementSeasons.singleSeriesLeague(ALPHA);
        Season afterRound1 = roundsSeason(league, 1, alphaFirst, ManagementApproval.opening());
        ManagementApproval first = updater.afterRound(afterRound1);
        Season afterRound2 = roundsSeason(league, 2, alphaFirst, first);
        ManagementApproval second = updater.afterRound(afterRound2);
        Season afterRound3 = roundsSeason(league, 3, alphaFirst, second);
        ManagementApproval third = updater.afterRound(afterRound3);
        return List.of(first, second, third);
    }

    private Season roundsSeason(League league, int closedRounds, List<String> table, ManagementApproval approval) {
        Season season = ManagementSeasons.afterRounds(league, closedRounds, table);
        return ManagementSeasons.withApproval(season, approval);
    }

    private Season wideWinForTheBottomTeam(List<String> ranking, String userTeam) {
        League league = rankedSingleGroup(ranking, userTeam);
        SeasonCalendar calendar = league.groups().getFirst().calendar();
        String leader = ranking.getFirst();
        String last = ranking.getLast();
        int firstLegRounds = ranking.size() - 1;
        int secondMeeting = firstLegRounds + 1;
        while (calendar.fixturesOf(secondMeeting).stream()
                .noneMatch(fixture -> isBetween(fixture.home(), fixture.away(), leader, last))) {
            secondMeeting++;
        }
        Season baseline = ManagementSeasons.afterRounds(league, secondMeeting, ranking);
        List<List<MatchResult>> rounds = new ArrayList<>(baseline.closedResults());
        List<MatchResult> finalRound = rounds.getLast().stream()
                .map(result -> withUnderdogWin(result, leader, last))
                .toList();
        rounds.set(rounds.size() - 1, finalRound);
        return new Season(league, rounds);
    }

    private League rankedSingleGroup(List<String> ranking, String userTeam) {
        League sourceLeague = ManagementSeasons.twoSeriesLeague(userTeam);
        List<LeagueTeam> teams = ranking.stream()
                .map(sourceLeague::teamNamed)
                .toList();
        long seed = sourceLeague.seed();
        SeasonCalendar calendar = new CalendarBuilder().build(ranking, seed);
        LeagueGroup group = new LeagueGroup("A", 1, teams, calendar);
        return new League(seed, List.of(group), userTeam);
    }

    private Season withFirstCupTurn(League league, List<String> ranking, CupTie userTie, int closedRounds) {
        List<String> otherTeams = ranking.stream()
                .filter(team -> !team.equals(userTie.home()) && !team.equals(userTie.away()))
                .toList();
        int byesCount = 8 - ranking.size();
        List<String> byes = otherTeams.subList(0, byesCount);
        List<CupTie> ties = new ArrayList<>();
        ties.add(userTie);
        for (int index = byesCount; index < otherTeams.size(); index += 2) {
            String home = otherTeams.get(index);
            String away = otherTeams.get(index + 1);
            ties.add(new CupTie(home, away, 1, 0, 0, 0, home, CupDecision.FULL_TIME));
        }
        CupTurnResult firstTurn = new CupTurnResult(1, ties, byes);
        CupSchedule schedule = new CupSchedule(List.of(closedRounds, closedRounds + 1, closedRounds + 2));
        Cup cup = new Cup(schedule, List.of(firstTurn));
        Season beforeCup = ManagementSeasons.afterRounds(league, closedRounds, ranking);
        return new Season(league, beforeCup.closedResults(), Absences.none(), cup);
    }

    private boolean isBetween(String home, String away, String leader, String last) {
        return (home.equals(leader) && away.equals(last)) || (home.equals(last) && away.equals(leader));
    }

    private MatchResult withUnderdogWin(MatchResult result, String leader, String last) {
        if (!isBetween(result.home(), result.away(), leader, last)) {
            return result;
        }
        boolean lastAtHome = result.home().equals(last);
        int homeGoals = lastAtHome ? 3 : 0;
        int awayGoals = lastAtHome ? 0 : 3;
        return new MatchResult(result.round(), result.home(), result.away(), homeGoals, awayGoals);
    }

    private Season cupSeason(League league, int closedRounds, List<CupTurnResult> turns,
            ManagementApproval approval) {
        Season season = ManagementSeasons.afterRoundsAndCupTurns(league, closedRounds, alphaFirst, turns);
        return ManagementSeasons.withApproval(season, approval);
    }

    private int totalOf(List<ApprovalChange> changes) {
        return changes.stream()
                .mapToInt(ApprovalChange::deltaTenths)
                .sum();
    }

    private List<ApprovalChange> concat(List<ApprovalChange> first, List<ApprovalChange> second) {
        List<ApprovalChange> all = new ArrayList<>(first);
        all.addAll(second);
        return all;
    }

    private ManagementProfile profileWith(int dropLimitTenths, int recentChangesKept, int streakLength) {
        ManagementProfile defaults = ManagementProfile.defaults();
        ApprovalScaleProfile scale = new ApprovalScaleProfile(500, 0, 1000, dropLimitTenths,
                List.of(200, 400, 600, 800), recentChangesKept, 350);
        StandingsImpactProfile standings = new StandingsImpactProfile(EARLY_JUDGING_ROUNDS, 1, 1, -10, 3);
        StreakProfile streak = new StreakProfile(streakLength, 30, -30);
        return new ManagementProfile(scale, defaults.matchImpact(), standings, streak, defaults.milestones());
    }

    private ManagementApprovalUpdater updaterWith(ManagementProfile profile) {
        MatchApprovalRule matchRule = matchRuleOf(profile);
        StandingsApprovalRule standingsRule = standingsRuleOf(profile);
        StreakApprovalRule streakRule = new StreakApprovalRule(profile.streak());
        MilestoneApprovalRule milestoneRule = milestoneRuleOf(profile);
        MovementPlanner planner = new MovementPlanner();
        return new ManagementApprovalUpdater(profile, matchRule, standingsRule, streakRule, milestoneRule,
                planner);
    }

    private MatchApprovalRule matchRuleOf(ManagementProfile profile) {
        MatchImpactProfile matchImpact = profile.matchImpact();
        ExpectedResultModel expectedResultModel = new ExpectedResultModel(matchImpact);
        return new MatchApprovalRule(new SquadStrengthMeter(), expectedResultModel, matchImpact);
    }

    private MilestoneApprovalRule milestoneRuleOf(ManagementProfile profile) {
        ExpectedResultModel expectedResultModel = new ExpectedResultModel(profile.matchImpact());
        CupObjectiveRule cupObjectiveRule = new CupObjectiveRule(new SquadStrengthMeter(), expectedResultModel,
                profile.milestones());
        MilestoneSurpriseCalculator surpriseCalculator = new MilestoneSurpriseCalculator(
                ExpectedPositionRanker.standard(), MovementProfile.defaults(), profile.milestones().surprise());
        return new MilestoneApprovalRule(profile.milestones(), cupObjectiveRule, surpriseCalculator);
    }

    private StandingsApprovalRule standingsRuleOf(ManagementProfile profile) {
        SeasonObjectiveRule objectiveRule = new SeasonObjectiveRule(ExpectedPositionRanker.standard(),
                profile.standingsImpact(), MovementProfile.defaults());
        StandingsCalculator calculator = new StandingsCalculator();
        return new StandingsApprovalRule(objectiveRule, calculator, profile.standingsImpact());
    }
}
