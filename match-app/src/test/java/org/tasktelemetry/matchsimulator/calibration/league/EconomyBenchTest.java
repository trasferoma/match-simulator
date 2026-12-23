package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.tasktelemetry.matchsimulator.calibration.SmallLeagueProfile;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.ClubFinanceProfile;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EconomyBenchTest {

    private static final int SEASONS = 2;
    private static final int TEAM_COUNT = SmallLeagueProfile.TEAMS_PER_GROUP * SmallLeagueProfile.DIVISION_COUNT;
    private static final List<Long> SEEDS = List.of(1L, 2L);
    private static final double PERCENT = 100.0;
    private static final ClubGroup MEDIUM_FIRST_SERIES = new ClubGroup(1, ClubSize.MEDIUM);
    private static final ClubGroup SMALL_SECOND_SERIES = new ClubGroup(2, ClubSize.SMALL);
    private static final int SOUND_SERIES_INCOME = 750;
    private static final int SOUND_GATE_INCOME = 250;
    private static final int SOUND_PAYROLL = 650;

    private final EconomyThresholds thresholds = EconomyThresholds.defaults();
    private final EconomyBenchConfig smallConfig = new EconomyBenchConfig(SEASONS, SEASONS, SEEDS,
            SmallLeagueProfile.create(), thresholds, 1);
    private final ClubFinanceProfile clubs = EconomyProfile.defaults().clubs();

    private EconomyReport report;

    @BeforeAll
    void playTheSmallChains() {
        report = run();
    }

    @Test
    void everyClubOfEverySeasonOfEverySeedHasItsRow() {
        assertThat(report.figures()).hasSize(SEEDS.size() * SEASONS * TEAM_COUNT);
    }

    @Test
    void theFirstSeasonOpensWithTheMarginOfTheClubSizeOverThePayroll() {
        List<ClubSeasonFigures> firstSeason = seasonRows(1);

        assertThat(firstSeason).hasSize(SEEDS.size() * TEAM_COUNT);
        for (ClubSeasonFigures row : firstSeason) {
            int marginPercent = clubs.openingMarginPercentOf(row.group().size());
            long budget = Math.round(row.payrollThousands() * (PERCENT + marginPercent) / PERCENT);
            assertThat(row.openingBalanceThousands()).isEqualTo((int) budget - row.payrollThousands());
            assertThat(row.seriesIncomeThousands()).isZero();
        }
    }

    @Test
    void theSecondSeasonOpensWithTheCarriedBalanceTheSeriesShareAndTheSalariesPaid() {
        Map<String, ClubSeasonFigures> firstByClub = firstSeasonByClub();

        for (ClubSeasonFigures row : seasonRows(2)) {
            ClubSeasonFigures previous = firstByClub.get(clubKey(row));
            int expectedShare = clubs.seriesIncomeOf(row.group().seriesRank(), row.group().size());
            assertThat(row.seriesIncomeThousands()).isEqualTo(expectedShare);
            assertThat(row.openingBalanceThousands())
                    .isEqualTo(previous.closingBalanceThousands() + expectedShare - row.payrollThousands());
        }
    }

    @Test
    void theHomeMatchesNeverTakeMoneyAwayAndEveryClubHasIncomeAndPayroll() {
        for (ClubSeasonFigures row : report.figures()) {
            assertThat(row.gateIncomeThousands()).isNotNegative();
            assertThat(row.incomeThousands()).isPositive();
            assertThat(row.payrollThousands()).isPositive();
            assertThat(row.expiringCount()).isBetween(0, row.contractCount());
        }
    }

    @Test
    void theClubSizeNeverChangesForTheSameClubAcrossSeasons() {
        Map<String, ClubSeasonFigures> firstByClub = firstSeasonByClub();

        for (ClubSeasonFigures row : seasonRows(2)) {
            ClubSeasonFigures previous = firstByClub.get(clubKey(row));
            assertThat(row.group().size()).isEqualTo(previous.group().size());
        }
    }

    @Test
    void everyLeaverHasASuccessorWithAContract() {
        for (ClubSeasonFigures row : report.figures()) {
            ClubTurnover turnover = row.turnover();
            assertThat(turnover.replacements()).hasSize(turnover.expiredLeavers() + turnover.otherLeavers());
            assertThat(row.renewedCount()).isBetween(0, row.expiringCount());
            for (Replacement replacement : turnover.replacements()) {
                assertThat(replacement.leaverSalaryThousands()).isPositive();
                assertThat(replacement.replacementSalaryThousands()).isPositive();
            }
        }
    }

    @Test
    void theReportHasOneEntryPerSeriesAndSizeCoveringEverySeasonAfterTheFirst() {
        List<GroupFigures> groups = report.steadyGroups();

        int clubSeasons = groups.stream()
                .mapToInt(GroupFigures::clubSeasons)
                .sum();
        long distinctGroups = groups.stream()
                .map(GroupFigures::group)
                .distinct()
                .count();
        assertThat(clubSeasons).isEqualTo(seasonRows(2).size());
        assertThat(distinctGroups).isEqualTo(groups.size());
        for (GroupFigures group : groups) {
            assertThat(report.render()).contains(group.group().label());
        }
    }

    @Test
    void theSameSeedsGiveTheSameReport() {
        String first = report.render();
        String second = run().render();

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theSeedsPlayedInParallelGiveTheSameReportAsTheSeedsPlayedOneAfterTheOther() {
        EconomyReport parallel = EconomyBench.runInParallel(smallConfig);

        assertThat(parallel.figures()).isEqualTo(report.figures());
    }

    @Test
    void aLeagueWhereEveryClubClosesInRedIsReportedOutsideTheThreshold() {
        List<ClubSeasonFigures> rows = new ArrayList<>();
        rows.add(row(1L, 2, "A", MEDIUM_FIRST_SERIES, -100, -50, SOUND_SERIES_INCOME, 1500));
        rows.add(row(1L, 2, "B", MEDIUM_FIRST_SERIES, -200, -120, SOUND_SERIES_INCOME, 1500));
        EconomyReport redReport = new EconomyReport(rows, thresholds, 2, 1);

        ThresholdOutcome outcome = redReport.thresholdOutcomes().get(0);

        assertThat(outcome.isRedWithinTheLimit()).isFalse();
        assertThat(outcome.isPayrollWithinTheBand()).isFalse();
        assertThat(redReport.isWithinThresholds()).isFalse();
        assertThat(redReport.render()).contains("AVVISO soglia non rispettata - " + MEDIUM_FIRST_SERIES.label());
    }

    @Test
    void aSoundLeagueIsReportedWithinTheThresholdWithoutWarnings() {
        List<ClubSeasonFigures> rows = new ArrayList<>();
        rows.add(soundRow(1L, 2, "A", MEDIUM_FIRST_SERIES));
        rows.add(soundRow(1L, 2, "B", MEDIUM_FIRST_SERIES));
        EconomyReport soundReport = new EconomyReport(rows, thresholds, 2, 1);

        assertThat(soundReport.isWithinThresholds()).isTrue();
        assertThat(soundReport.render()).doesNotContain("AVVISO");
    }

    @Test
    void thePayrollShareOutsideTheBandIsReportedEvenWithNoClubInRed() {
        ClubSeasonFigures cheap = row(1L, 2, "A", MEDIUM_FIRST_SERIES, 0, SOUND_GATE_INCOME, SOUND_SERIES_INCOME, 300);
        EconomyReport cheapReport = new EconomyReport(List.of(cheap), thresholds, 2, 1);

        ThresholdOutcome outcome = cheapReport.thresholdOutcomes().get(0);

        assertThat(outcome.isRedWithinTheLimit()).isTrue();
        assertThat(outcome.isPayrollWithinTheBand()).isFalse();
        assertThat(outcome.isWithin()).isFalse();
    }

    @Test
    void theFirstSeasonNeverEntersTheThresholdMeasure() {
        List<ClubSeasonFigures> rows = new ArrayList<>();
        rows.add(row(1L, 1, "A", MEDIUM_FIRST_SERIES, -500, -400, 0, 5000));
        rows.add(soundRow(1L, 2, "A", MEDIUM_FIRST_SERIES));
        EconomyReport mixed = new EconomyReport(rows, thresholds, 2, 1);

        List<ThresholdOutcome> outcomes = mixed.thresholdOutcomes();

        assertThat(outcomes).hasSize(1);
        assertThat(outcomes.get(0).measured().clubSeasons()).isEqualTo(1);
        assertThat(outcomes.get(0).isWithin()).isTrue();
    }

    @Test
    void onlyTheMeasuredSeasonEntersTheThresholdMeasure() {
        List<ClubSeasonFigures> rows = new ArrayList<>();
        rows.add(row(1L, 2, "A", MEDIUM_FIRST_SERIES, -500, -400, SOUND_SERIES_INCOME, 5000));
        rows.add(soundRow(1L, 3, "A", MEDIUM_FIRST_SERIES));
        EconomyReport lateMeasure = new EconomyReport(rows, thresholds, 3, 1);

        List<ThresholdOutcome> outcomes = lateMeasure.thresholdOutcomes();

        assertThat(outcomes).hasSize(1);
        assertThat(outcomes.get(0).measured().rows()).extracting(ClubSeasonFigures::seasonNumber).containsOnly(3);
        assertThat(lateMeasure.isWithinThresholds()).isTrue();
    }

    @Test
    void theThresholdIsJudgedForEverySeriesAndSizeGroupOnItsOwn() {
        List<ClubSeasonFigures> rows = new ArrayList<>();
        rows.add(soundRow(1L, 2, "A", MEDIUM_FIRST_SERIES));
        rows.add(row(1L, 2, "B", SMALL_SECOND_SERIES, -300, -250, SOUND_SERIES_INCOME, 1500));
        EconomyReport twoGroups = new EconomyReport(rows, thresholds, 2, 1);

        List<ThresholdOutcome> outcomes = twoGroups.thresholdOutcomes();

        assertThat(outcomes).extracting(outcome -> outcome.measured().group())
                .containsExactly(MEDIUM_FIRST_SERIES, SMALL_SECOND_SERIES);
        assertThat(outcomes).extracting(ThresholdOutcome::isWithin).containsExactly(true, false);
    }

    @Test
    void theReplacementShareWithALowerSalaryIsJudgedAgainstItsMinimum() {
        Replacement cheaper = new Replacement(800, 300, 0.6, 0.3);
        Replacement dearer = new Replacement(300, 400, 0.4, 0.3);
        ReplacementFigures mostlyDear = new ReplacementFigures("test", List.of(cheaper, dearer, dearer));
        ReplacementFigures mostlyCheap = new ReplacementFigures("test",
                List.of(cheaper, cheaper, cheaper, cheaper, dearer));

        assertThat(mostlyDear.isWithin(thresholds)).isFalse();
        assertThat(mostlyCheap.isWithin(thresholds)).isTrue();
        assertThat(mostlyDear.render(thresholds, true)).startsWith("AVVISO");
        assertThat(mostlyCheap.render(thresholds, true)).doesNotContain("AVVISO");
    }

    @Test
    void theTailCountsTheClubSeasonsOverTheHighPayrollLimitOverTheSeriesShareAndWithAThinOpening() {
        List<ClubSeasonFigures> rows = List.of(
                row(1L, 2, "A", MEDIUM_FIRST_SERIES, 0, 250, 750, 650),
                row(1L, 2, "B", MEDIUM_FIRST_SERIES, 100, 350, 750, 800),
                row(1L, 2, "C", MEDIUM_FIRST_SERIES, 0, 250, 750, 750),
                row(1L, 2, "D", MEDIUM_FIRST_SERIES, 0, 250, 750, 1000),
                row(1L, 2, "E", MEDIUM_FIRST_SERIES, 100, 800, 300, 600));

        PayrollTail tail = new PayrollTail(rows, 75);

        assertThat(tail.highPayrollShare()).isEqualTo(0.4);
        assertThat(tail.aboveSeriesIncomeShare()).isEqualTo(0.6);
        assertThat(tail.thinOpeningShare()).isEqualTo(0.6);
    }

    @Test
    void theTailPercentileTakesTheNearestRankOfTheSortedRatiosAndTheMaximumTheLargest() {
        List<ClubSeasonFigures> rows = new ArrayList<>();
        for (int tenth = 10; tenth >= 1; tenth--) {
            String team = "Club" + tenth;
            rows.add(row(1L, 2, team, MEDIUM_FIRST_SERIES, 0, 250, 750, tenth * 100));
        }

        PayrollTail tail = new PayrollTail(rows, 75);

        assertThat(tail.ninetiethPercentilePayrollRatio()).isEqualTo(0.9);
        assertThat(tail.maxPayrollRatio()).isEqualTo(1.0);
    }

    @Test
    void aClubWhoseBalanceFallsBelowZeroForTheDriftSeasonsIsCountedAsRedDrift() {
        List<ClubSeasonFigures> rows = List.of(
                closing(1, "A", 100),
                closing(2, "A", -10),
                closing(3, "A", -50),
                closing(4, "A", -90),
                closing(1, "B", 100),
                closing(2, "B", 300),
                closing(3, "B", 500),
                closing(4, "B", 900),
                closing(1, "C", 100),
                closing(2, "C", 200),
                closing(3, "C", 150),
                closing(4, "C", 300));

        Map<ClubGroup, DriftCount> counts = new BalanceDriftMeter(3).measure(rows);

        assertThat(counts.get(MEDIUM_FIRST_SERIES)).isEqualTo(new DriftCount(1, 1));
    }

    @Test
    void theMeasuredSeasonCannotBeTheFirstOneBecauseItHasNoSeriesShare() {
        assertThatThrownBy(() -> new EconomyBenchConfig(SEASONS, 1, SEEDS, SmallLeagueProfile.create(), thresholds, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("measured season");
    }

    @Test
    void theDefaultsMeasureTheLastOfFiveSeasonsOfThreeSeeds() {
        EconomyBenchConfig defaults = EconomyBenchConfig.defaults();

        assertThat(defaults.seasonsPerChain()).isEqualTo(5);
        assertThat(defaults.measuredSeason()).isEqualTo(defaults.seasonsPerChain());
        assertThat(defaults.seeds()).hasSize(3);
    }

    @Test
    void theLimitsOfTheThresholdBelongToTheAllowedBand() {
        assertThat(outcomeWithRedClubs(1, 10).isRedWithinTheLimit()).isTrue();
        assertThat(outcomeWithRedClubs(2, 10).isRedWithinTheLimit()).isFalse();
        assertThat(outcomeWithPayroll(550).isPayrollWithinTheBand()).isTrue();
        assertThat(outcomeWithPayroll(549).isPayrollWithinTheBand()).isFalse();
        assertThat(outcomeWithPayroll(750).isPayrollWithinTheBand()).isTrue();
        assertThat(outcomeWithPayroll(751).isPayrollWithinTheBand()).isFalse();
    }

    @Test
    void everyReplacementComparesTheContractOfTheLeaverWithTheContractOfItsSuccessorInTheSameClub() {
        long seed = 3L;
        League league = LeagueFactory.standard().create(SmallLeagueProfile.create(), seed);
        Season season = FirstSeasonStarter.standardWithoutMarket().start(league);
        EconomySeasonMeasurer measurer = EconomySeasonMeasurer.standard();
        Map<String, Integer> openingBalances = measurer.openingBalancesOf(season);
        LeagueSimulator.standard().simulateSeason(season);
        Season next = NextSeasonStarter.standard().startNextSeason(season);

        List<ClubSeasonFigures> figures = measurer.measure(seed, season, openingBalances, next);

        int comparedReplacements = 0;
        for (ClubSeasonFigures row : figures) {
            List<List<Integer>> expected = salaryPairsOfTheSwaps(season, next, row.teamName());
            List<List<Integer>> measured = salaryPairsOf(row.turnover());
            assertThat(measured).isEqualTo(expected);
            comparedReplacements += measured.size();
        }
        assertThat(comparedReplacements).isPositive();
    }

    private EconomyReport run() {
        return EconomyBench.standard(smallConfig).run();
    }

    private List<ClubSeasonFigures> seasonRows(int seasonNumber) {
        return report.figures().stream()
                .filter(row -> row.seasonNumber() == seasonNumber)
                .toList();
    }

    private Map<String, ClubSeasonFigures> firstSeasonByClub() {
        Map<String, ClubSeasonFigures> byClub = new LinkedHashMap<>();
        for (ClubSeasonFigures row : seasonRows(1)) {
            byClub.put(clubKey(row), row);
        }
        return byClub;
    }

    private String clubKey(ClubSeasonFigures row) {
        return row.seed() + "/" + row.teamName();
    }

    private ThresholdOutcome outcomeWithRedClubs(int redClubs, int clubs) {
        List<ClubSeasonFigures> rows = new ArrayList<>();
        for (int index = 0; index < clubs; index++) {
            String team = "Club" + index;
            boolean isRed = index < redClubs;
            ClubSeasonFigures row = isRed
                    ? row(1L, 2, team, MEDIUM_FIRST_SERIES, 0, -1, SOUND_SERIES_INCOME, SOUND_PAYROLL)
                    : soundRow(1L, 2, team, MEDIUM_FIRST_SERIES);
            rows.add(row);
        }
        EconomyReport redClubsReport = new EconomyReport(rows, thresholds, 2, 1);
        return redClubsReport.thresholdOutcomes().get(0);
    }

    private ThresholdOutcome outcomeWithPayroll(int payroll) {
        ClubSeasonFigures row = row(1L, 2, "A", MEDIUM_FIRST_SERIES, 0, SOUND_GATE_INCOME, SOUND_SERIES_INCOME,
                payroll);
        EconomyReport payrollReport = new EconomyReport(List.of(row), thresholds, 2, 1);
        return payrollReport.thresholdOutcomes().get(0);
    }

    private List<List<Integer>> salaryPairsOfTheSwaps(Season finished, Season next, String teamName) {
        List<Player> before = finished.league().teamNamed(teamName).squad().players();
        List<Player> after = next.league().teamNamed(teamName).squad().players();
        List<List<Integer>> pairs = new ArrayList<>();
        for (int position = 0; position < before.size(); position++) {
            Player leaver = before.get(position);
            Player successor = after.get(position);
            if (!leaver.name().equals(successor.name())) {
                int leaverSalary = salaryOf(finished, teamName, leaver);
                int successorSalary = salaryOf(next, teamName, successor);
                pairs.add(List.of(leaverSalary, successorSalary));
            }
        }
        return pairs;
    }

    private int salaryOf(Season season, String teamName, Player player) {
        PlayerId id = season.league().idOf(teamName, player.name());
        return season.economy().contracts().contractOf(id).orElseThrow().salaryThousands();
    }

    private List<List<Integer>> salaryPairsOf(ClubTurnover turnover) {
        return turnover.replacements().stream()
                .map(replacement -> List.of(replacement.leaverSalaryThousands(),
                        replacement.replacementSalaryThousands()))
                .toList();
    }

    private ClubSeasonFigures soundRow(long seed, int season, String team, ClubGroup group) {
        return row(seed, season, team, group, 0, SOUND_GATE_INCOME, SOUND_SERIES_INCOME, SOUND_PAYROLL);
    }

    private ClubSeasonFigures closing(int season, String team, int closingBalance) {
        return row(1L, season, team, MEDIUM_FIRST_SERIES, 0, closingBalance, SOUND_SERIES_INCOME, SOUND_PAYROLL);
    }

    private ClubSeasonFigures row(long seed, int season, String team, ClubGroup group, int opening, int closing,
            int seriesIncome, int payroll) {
        return new ClubSeasonFigures(seed, season, team, group, opening, closing, seriesIncome, payroll, 21, 3,
                ClubTurnover.none());
    }
}
