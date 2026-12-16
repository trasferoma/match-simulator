package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.tasktelemetry.matchsimulator.calibration.SmallLeagueProfile;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.MovementKind;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MarketBenchTest {

    private static final int SEASONS = 2;
    private static final int TEAM_COUNT = SmallLeagueProfile.TEAMS_PER_GROUP * SmallLeagueProfile.DIVISION_COUNT;
    private static final List<Long> SEEDS = List.of(1L, 2L);
    private static final int WEALTH_PERCENT = 25;
    private static final ClubGroup MEDIUM_FIRST_SERIES = new ClubGroup(1, ClubSize.MEDIUM);

    private final EconomyThresholds thresholds = EconomyThresholds.defaults();
    private final MarketBenchConfig smallConfig = new MarketBenchConfig(SEASONS, SEASONS, SEEDS,
            SmallLeagueProfile.create(), thresholds, WEALTH_PERCENT);

    private MarketReport report;

    @BeforeAll
    void playTheSmallChains() {
        report = run();
    }

    @Test
    void everyClubOfEverySeasonOfEverySeedHasItsRowInBothBranches() {
        for (MarketBranch branch : MarketBranch.values()) {
            assertThat(report.rowsOf(branch)).hasSize(SEEDS.size() * SEASONS * TEAM_COUNT);
        }
    }

    @Test
    void aClubIsMarkedAsPromotedOnlyInTheSeasonAfterItsPromotion() {
        for (MarketBranch branch : MarketBranch.values()) {
            List<ClubMarketRow> firstSeason = seasonRows(branch, 1);
            List<ClubMarketRow> secondSeason = seasonRows(branch, 2);

            long promotedInTheFirst = firstSeason.stream()
                    .filter(ClubMarketRow::isPromotion)
                    .count();
            long markedInTheSecond = secondSeason.stream()
                    .filter(ClubMarketRow::promotedIntoSeason)
                    .count();
            assertThat(firstSeason).noneMatch(ClubMarketRow::promotedIntoSeason);
            assertThat(markedInTheSecond).isEqualTo(promotedInTheFirst);
        }
    }

    @Test
    void withTheMarketTheClubsTradeAndWithoutItNothingMoves() {
        int tradesWithTheMarket = report.withMarket().stream()
                .mapToInt(season -> season.flow().purchases())
                .sum();

        assertThat(tradesWithTheMarket).isPositive();
        for (MarketSeasonFigures season : report.withoutMarket()) {
            assertThat(season.flow().open()).isFalse();
            assertThat(season.flow().transfers()).isEmpty();
        }
    }

    @Test
    void theAccountsWithoutTheMarketAreTheOnesOfTheEconomyBench() {
        EconomyBenchConfig economyConfig = new EconomyBenchConfig(SEASONS, SEASONS, SEEDS,
                SmallLeagueProfile.create(), thresholds, 1);
        EconomyReport economyReport = EconomyBench.standard(economyConfig).run();

        List<String> expected = economyReport.figures().stream()
                .map(this::accountsKey)
                .toList();
        List<String> measured = report.rowsOf(MarketBranch.WITHOUT_MARKET).stream()
                .map(row -> accountsKey(row.accounts()))
                .toList();

        assertThat(measured).isEqualTo(expected);
    }

    @Test
    void theEntriesOfTheMarketBySourceAddUpToItsGrowthPlusTheExitsAndThePurchases() {
        for (MarketSeasonFigures season : report.withMarket()) {
            MarketFlow flow = season.flow();

            assertThat(flow.open()).isTrue();
            assertThat(flow.generated() + flow.releasedEntered() + flow.newListings())
                    .isEqualTo(flow.nextStartSize() - flow.startSize() + flow.exits() + flow.purchases());
        }
    }

    @Test
    void theShareOfPromotedClubsRelegatedAtOnceIsComputedOnThePromotedOnly() {
        List<ClubMarketRow> rows = List.of(
                clubRow("A", true, MovementKind.RELEGATED),
                clubRow("B", true, MovementKind.STAYED),
                clubRow("C", false, MovementKind.RELEGATED),
                clubRow("D", false, MovementKind.STAYED));
        MarketSeasonFigures season = new MarketSeasonFigures(1L, 2, rows, MarketFlow.closed());
        MarketReport handMade = new MarketReport(List.of(), List.of(season), thresholds, 2, WEALTH_PERCENT);

        PromotionFigures figures = handMade.promotionsOf(MarketBranch.WITHOUT_MARKET).get(0);

        assertThat(figures.promotedCount()).isEqualTo(2);
        assertThat(figures.relegatedCount()).isEqualTo(1);
        assertThat(figures.relegatedShare()).isEqualTo(0.5);
    }

    @Test
    void theOpeningBalanceGivesBackThePricesAndTheRemainingSalariesOfTheMarket() {
        League league = LeagueFactory.standard().create(SmallLeagueProfile.create(), 1L);
        Season finished = FirstSeasonStarter.standard().start(league);
        LeagueSimulator simulator = LeagueSimulator.standard();
        while (!finished.isOver()) {
            simulator.simulateRound(finished);
        }
        Season next = NextSeasonStarter.standard().startNextSeason(finished);
        List<LeagueTeam> teams = finished.league().groups().get(0).teams();
        String seller = teams.get(0).name();
        String buyer = teams.get(1).name();
        String bystander = teams.get(2).name();
        Transfer sold = new Transfer(PlayerId.of(1), "Sold", Optional.of(seller), buyer, 100,
                TransferReason.REINFORCEMENT);
        Transfer signed = new Transfer(PlayerId.of(2), "Signed", Optional.empty(), buyer, 50,
                TransferReason.REINFORCEMENT);
        ChargedTransfer chargedSold = new ChargedTransfer(sold, 40);
        ChargedTransfer chargedSigned = new ChargedTransfer(signed, 30);
        SeasonObservation observed = observationWithZeroBalances(finished, List.of(chargedSold, chargedSigned));

        MarketSeasonFigures figures = MarketSeasonMeasurer.standard().measure(1L, finished, observed, next,
                Set.of());

        assertThat(openingBalanceOf(figures, seller)).isEqualTo(100);
        assertThat(openingBalanceOf(figures, buyer)).isEqualTo(-220);
        assertThat(openingBalanceOf(figures, bystander)).isZero();
    }

    @Test
    void theSameSeedsGiveTheSameReport() {
        String first = report.render();
        String second = run().render();

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theSeedsPlayedInParallelGiveTheSameReportAsTheSeedsPlayedOneAfterTheOther() {
        MarketReport parallel = MarketBench.runInParallel(smallConfig);

        assertThat(parallel.render()).isEqualTo(report.render());
    }

    private MarketReport run() {
        return MarketBench.standard(smallConfig).run();
    }

    private List<ClubMarketRow> seasonRows(MarketBranch branch, int seasonNumber) {
        return report.rowsOf(branch).stream()
                .filter(row -> row.seasonNumber() == seasonNumber)
                .toList();
    }

    private SeasonObservation observationWithZeroBalances(Season season, List<ChargedTransfer> transfers) {
        Map<String, Integer> balances = new LinkedHashMap<>();
        Map<String, ClubRosterFigures> rosters = new LinkedHashMap<>();
        ClubRosterFigures emptyRoster = new ClubRosterFigures(List.of(), 0, Map.of(), Map.of(), List.of(), 0);
        for (LeagueGroup group : season.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                balances.put(team.name(), 0);
                rosters.put(team.name(), emptyRoster);
            }
        }
        return new SeasonObservation(balances, 0, 0, 0, transfers, rosters);
    }

    private int openingBalanceOf(MarketSeasonFigures figures, String teamName) {
        return figures.clubs().stream()
                .filter(row -> row.teamName().equals(teamName))
                .findFirst()
                .orElseThrow()
                .accounts()
                .openingBalanceThousands();
    }

    private String accountsKey(ClubSeasonFigures figures) {
        return figures.seed() + "/" + figures.seasonNumber() + "/" + figures.teamName() + ": "
                + figures.group().label() + " " + figures.openingBalanceThousands() + " "
                + figures.closingBalanceThousands() + " " + figures.seriesIncomeThousands() + " "
                + figures.payrollThousands() + " " + figures.contractCount() + " " + figures.expiringCount();
    }

    private ClubMarketRow clubRow(String team, boolean promoted, MovementKind movement) {
        ClubSeasonFigures accounts = new ClubSeasonFigures(1L, 2, team, MEDIUM_FIRST_SERIES, 0, 0, 0, 0, 21, 3,
                ClubTurnover.none());
        ClubRosterFigures roster = new ClubRosterFigures(List.of(), 0, Map.of(), Map.of(), List.of(), 0);
        return new ClubMarketRow(1L, 2, team, MEDIUM_FIRST_SERIES, promoted, movement, 1, accounts, 0.5, roster, 0);
    }
}
