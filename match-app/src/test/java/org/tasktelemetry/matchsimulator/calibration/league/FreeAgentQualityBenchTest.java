package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntToDoubleFunction;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.calibration.SmallLeagueProfile;
import org.tasktelemetry.matchsimulator.calibration.league.FreeAgentQualityObserver.Observation;
import org.tasktelemetry.matchsimulator.calibration.league.FreeAgentQualityObserver.Round;
import org.tasktelemetry.matchsimulator.calibration.league.FreeAgentQualityObserver.SeriesRole;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;

class FreeAgentQualityBenchTest {

    private static final double TOLERANCE = 1e-9;
    private static final int REFERENCE_SALARY = 100;
    private static final int SEASON_ROUNDS = 30;
    private static final double OVERALL_EXTRA = 0.5;
    private static final PlayerValuer VALUER = FreeAgentQualityBench.standardValuer();

    @Test
    void theObserverKeepsTheBestLevelOfEachRoleAndZeroWhereNobodyIsFree() {
        Season season = startedSeason();
        Player weakForward = uniformPlayer("Weak Forward", Role.FORWARD, 50);
        Player strongForward = uniformPlayer("Strong Forward", Role.FORWARD, 90);
        Player defender = uniformPlayer("Only Defender", Role.DEFENDER, 70);
        TransferMarket market = marketOf(season.league(), weakForward, strongForward, defender);
        season.recordMarket(market);
        FreeAgentQualityObserver observer = FreeAgentQualityObserver.start(season, VALUER);

        observer.afterRound(season);

        Round round = observer.result().rounds().get(0);
        double bestForward = bestOfTheRole(round, Role.FORWARD);
        double bestDefender = bestOfTheRole(round, Role.DEFENDER);
        double bestGoalkeeper = bestOfTheRole(round, Role.GOALKEEPER);
        double bestMidfielder = bestOfTheRole(round, Role.MIDFIELDER);
        double strongForwardLevel = VALUER.levelFractionOf(strongForward);
        double defenderLevel = VALUER.levelFractionOf(defender);
        assertThat(bestForward).isEqualTo(strongForwardLevel);
        assertThat(bestDefender).isEqualTo(defenderLevel);
        assertThat(bestGoalkeeper).isZero();
        assertThat(bestMidfielder).isZero();
        assertThat(round.bestOverall().get(Role.FORWARD)).isEqualTo(strongForwardLevel);
        assertThat(round.bestOverall().get(Role.DEFENDER)).isEqualTo(defenderLevel);
        assertThat(round.bestOverall().get(Role.GOALKEEPER)).isZero();
        assertThat(round.freeAgents()).isEqualTo(3);
    }

    @Test
    void theReportAveragesRounds13To25OfEachSeasonAndTakesTheMinimumAlongTheWholeSeasonBothPerSeriesAndOverall() {
        SeriesRole key = new SeriesRole(1, Role.FORWARD);
        Observation firstSeason = seasonWithLevelPerRound(key, round -> round / 100.0);
        Observation secondSeason = seasonWithLevelPerRound(key, round -> round / 50.0);
        List<Observation> beforeSeasons = List.of(firstSeason, secondSeason);
        List<Observation> afterSeasons = List.of(firstSeason);
        Map<FreeAgentQualityBranch, List<Observation>> observations = Map.of(
                FreeAgentQualityBranch.BEFORE, beforeSeasons,
                FreeAgentQualityBranch.AFTER, afterSeasons);
        FreeAgentQualityReport report = new FreeAgentQualityReport(observations);

        double mean = report.meanLevelOfTheBest(FreeAgentQualityBranch.BEFORE, 1, Role.FORWARD);
        double minimum = report.meanSeasonMinimum(FreeAgentQualityBranch.BEFORE, 1, Role.FORWARD);

        double overallMean = report.meanOverallLevelOfTheBest(FreeAgentQualityBranch.BEFORE, Role.FORWARD);
        double overallMinimum = report.meanOverallSeasonMinimum(FreeAgentQualityBranch.BEFORE, Role.FORWARD);

        double expectedMean = (0.19 + 0.38) / 2;
        double expectedMinimum = (0.01 + 0.02) / 2;
        Offset<Double> tolerance = within(TOLERANCE);
        assertThat(mean).isCloseTo(expectedMean, tolerance);
        assertThat(minimum).isCloseTo(expectedMinimum, tolerance);
        assertThat(overallMean).isCloseTo(expectedMean + OVERALL_EXTRA, tolerance);
        assertThat(overallMinimum).isCloseTo(expectedMinimum + OVERALL_EXTRA, tolerance);
    }

    @Test
    void theTwoBranchesStartFromTheirOwnProfiles() {
        List<Long> seeds = List.of(1L);
        LeagueProfile league = leagueWithEightTeamsPerGroup();
        EconomyThresholds thresholds = EconomyThresholds.defaults();
        MarketBenchConfig config = new MarketBenchConfig(2, 2, seeds, league, thresholds, 25);
        FreeAgentQualityBench beforeBench = FreeAgentQualityBench.standard(config, FreeAgentQualityBranch.BEFORE);
        FreeAgentQualityBench afterBench = FreeAgentQualityBench.standard(config, FreeAgentQualityBranch.AFTER);

        List<Observation> before = beforeBench.playChain(1L);
        List<Observation> after = afterBench.playChain(1L);

        int lotRound = FreeAgentQualityBranch.AFTER.profile().lot().roundsBetweenLots() - 1;
        assertThat(totalPoolAtStart(after.get(1))).isGreaterThan(totalPoolAtStart(before.get(1)));
        assertThat(freeAgentsGrowthAt(after.get(0), lotRound)).isPositive();
        assertThat(freeAgentsGrowthAt(after.get(1), lotRound)).isPositive();
        assertThat(freeAgentsGrowthAt(before.get(0), lotRound)).isNotPositive();
        assertThat(freeAgentsGrowthAt(before.get(1), lotRound)).isNotPositive();
    }

    private static int totalPoolAtStart(Observation season) {
        return season.poolAtStartBySeries().values().stream()
                .mapToInt(Integer::intValue)
                .sum();
    }

    private static int freeAgentsGrowthAt(Observation season, int roundIndex) {
        List<Round> rounds = season.rounds();
        int atRound = rounds.get(roundIndex).freeAgents();
        int before = rounds.get(roundIndex - 1).freeAgents();
        return atRound - before;
    }

    private static LeagueProfile leagueWithEightTeamsPerGroup() {
        TierBand strong = new TierBand(TeamTier.STRONG, 2, 71, 80);
        TierBand medium = new TierBand(TeamTier.MEDIUM, 4, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        List<TierBand> bands = List.of(strong, medium, weak);
        DivisionProfile first = new DivisionProfile("A", 1, bands, 0);
        DivisionProfile second = DivisionProfile.lowerThan(first, "B", -10);
        DivisionProfile third = DivisionProfile.lowerThan(first, "C", -20);
        List<DivisionProfile> divisions = List.of(first, second, third);
        AgeProfile ageProfile = AgeProfile.defaults();
        return new LeagueProfile(divisions, 3, 40, 70, ageProfile);
    }

    private static double bestOfTheRole(Round round, Role role) {
        return round.bestLevels().entrySet().stream()
                .filter(entry -> entry.getKey().role() == role)
                .mapToDouble(Map.Entry::getValue)
                .max()
                .orElseThrow();
    }

    private static Observation seasonWithLevelPerRound(SeriesRole key, IntToDoubleFunction level) {
        List<Round> rounds = new ArrayList<>();
        for (int round = 1; round <= SEASON_ROUNDS; round++) {
            double bestLevel = level.applyAsDouble(round);
            Map<SeriesRole, Double> bestLevels = Map.of(key, bestLevel);
            Map<Role, Double> bestOverall = Map.of(Role.FORWARD, bestLevel + OVERALL_EXTRA);
            Round observedRound = new Round(bestLevels, bestOverall, 0, 0);
            rounds.add(observedRound);
        }
        Map<Integer, Integer> pool = Map.of(1, 10);
        return new Observation(1, pool, rounds);
    }

    private static Season startedSeason() {
        LeagueFactory factory = LeagueFactory.standard();
        LeagueProfile smallLeague = SmallLeagueProfile.create();
        League league = factory.create(smallLeague, 1L);
        FirstSeasonStarter starter = FirstSeasonStarter.standardWithoutMarket();
        return starter.start(league);
    }

    private static TransferMarket marketOf(League league, Player... players) {
        List<FreeAgent> freeAgents = new ArrayList<>();
        int firstId = league.nextPlayerId();
        for (int index = 0; index < players.length; index++) {
            PlayerId id = PlayerId.of(firstId + index);
            FreeAgent freeAgent = new FreeAgent(id, players[index], REFERENCE_SALARY, 0);
            freeAgents.add(freeAgent);
        }
        List<SaleListing> noListings = List.of();
        List<Transfer> noTransfers = List.of();
        return TransferMarket.of(freeAgents, noListings, noTransfers);
    }

    private static Player uniformPlayer(String name, Role role, int value) {
        PlayerAttributes attributes = new PlayerAttributes(value, value, value, value, value, value, value, value,
                value);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }
}
