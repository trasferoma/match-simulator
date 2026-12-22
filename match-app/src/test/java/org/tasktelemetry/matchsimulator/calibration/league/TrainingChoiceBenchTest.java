package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.calibration.SmallLeagueProfile;
import org.tasktelemetry.matchsimulator.calibration.league.MoraleReport.StrengthThird;
import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.PolicyOutcome;
import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.ThirdPoints;
import org.tasktelemetry.matchsimulator.calibration.league.TrainingChoiceReport.TrainingPolicy;
import org.tasktelemetry.matchsimulator.league.cup.UserCupMatchFinder;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TrainingChoiceBenchTest {

    private static final int SEASONS = 2;
    private static final long SEED = 1L;
    private static final List<Long> SEEDS = List.of(SEED);
    private static final double THRESHOLD = 0.03;
    private static final int MATCHES_PER_THIRD = 100;
    private static final int NEVER_POINTS_PER_THIRD = 150;

    private final ManagementBenchConfig smallConfig = new ManagementBenchConfig(SEASONS, SEEDS);
    private final TrainingChoiceBench bench = benchWithThreads(1);

    private TrainingChoiceReport report;

    @BeforeAll
    void playTheSmallChains() {
        report = bench.run();
    }

    @Test
    void everyPolicyHasARowForEveryThirdOfStrengthAndTheReportDeclaresItsLimit() {
        assertThat(report.outcomes()).extracting(PolicyOutcome::policy).containsExactly(TrainingPolicy.values());
        for (PolicyOutcome outcome : report.outcomes()) {
            assertThat(outcome.thirds()).extracting(ThirdPoints::third).containsExactly(StrengthThird.values());
            assertThat(outcome.thirds()).allSatisfy(points -> assertThat(points.matches()).isPositive());
        }

        String text = report.render();

        assertThat(text).contains("mai", "sempre Riposo", "sempre Extra");
        assertThat(text).contains("limite: il banco misura solo le giornate di campionato");
    }

    @Test
    void thePolicyChoosesWhenNoCupTurnWaitsForTheUserAndDoesNotWhenOneDoes() {
        Season noCupTurnWaiting = seasonWithUser();
        Season cupTurnWaiting = seasonWithTheUserCupTurnWaiting();
        TrainingChain chain = TrainingChain.standard(SEASONS);

        chain.applyPolicy(noCupTurnWaiting, TrainingPolicy.ALWAYS_REST);
        chain.applyPolicy(cupTurnWaiting, TrainingPolicy.ALWAYS_REST);

        assertThat(noCupTurnWaiting.training().pendingChoice()).contains(TrainingChoice.REST);
        assertThat(cupTurnWaiting.training().isFree()).isTrue();
    }

    @Test
    void playingOnThreeThreadsGivesTheSameTalliesAsPlayingOnOne() {
        TrainingChoiceReport parallelReport = benchWithThreads(3).run();

        assertThat(parallelReport.outcomes()).isEqualTo(report.outcomes());
    }

    @Test
    void replayingOnePolicyAndReusingTheSavedTalliesGivesTheSameReport(@TempDir Path folder) {
        Path file = folder.resolve("tallies.properties");
        new TrainingChoiceTallyStore(smallConfig).save(file, report.outcomes());
        String[] arguments = {String.valueOf(SEASONS), String.valueOf(SEED), "--policies=ALWAYS_EXTRA",
                "--reuse=" + file};
        TrainingChoiceOptions options = TrainingChoiceOptions.parse(arguments);

        TrainingChoiceReport reusedReport = bench.run(options);

        assertThat(reusedReport.render()).isEqualTo(report.render());
    }

    @Test
    void talliesSavedWithOtherSeedsAreRefused(@TempDir Path folder) {
        Path file = folder.resolve("tallies.properties");
        new TrainingChoiceTallyStore(smallConfig).save(file, report.outcomes());
        ManagementBenchConfig otherSeeds = new ManagementBenchConfig(SEASONS, List.of(SEED + 1));
        TrainingChoiceTallyStore otherStore = new TrainingChoiceTallyStore(otherSeeds);

        assertThatThrownBy(() -> otherStore.load(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("different configuration");
    }

    @ParameterizedTest
    @CsvSource({"5, 5, 5, sì", "5, 2, 5, no"})
    void aPolicyIsFlaggedAlwaysConvenientOnlyWhenTheGainBeatsTheThresholdInEveryThird(int strongestGain,
            int middleGain, int weakestGain, String expectedVerdict) {
        PolicyOutcome never = outcomeWithGains(TrainingPolicy.NEVER, 0, 0, 0);
        PolicyOutcome rest = outcomeWithGains(TrainingPolicy.ALWAYS_REST, strongestGain, middleGain, weakestGain);
        TrainingChoiceReport table = new TrainingChoiceReport(smallConfig, THRESHOLD, List.of(never, rest));

        String text = table.render();

        assertThat(text).contains("sempre conveniente (differenza oltre 0.030 in tutte le fasce): " + expectedVerdict);
    }

    private TrainingChoiceBench benchWithThreads(int threads) {
        return TrainingChoiceBench.standard(smallConfig, THRESHOLD, SmallLeagueProfile.create(), threads);
    }

    private PolicyOutcome outcomeWithGains(TrainingPolicy policy, int strongestGain, int middleGain,
            int weakestGain) {
        ThirdPoints strongest = pointsWithGain(StrengthThird.STRONGEST, strongestGain);
        ThirdPoints middle = pointsWithGain(StrengthThird.MIDDLE, middleGain);
        ThirdPoints weakest = pointsWithGain(StrengthThird.WEAKEST, weakestGain);
        return new PolicyOutcome(policy, List.of(strongest, middle, weakest));
    }

    private ThirdPoints pointsWithGain(StrengthThird third, int gain) {
        return new ThirdPoints(third, MATCHES_PER_THIRD, NEVER_POINTS_PER_THIRD + gain);
    }

    private Season seasonWithUser() {
        LeagueFactory factory = LeagueFactory.standard();
        League league = factory.create(SmallLeagueProfile.create(), SEED);
        String userTeamName = league.groups().get(0).teamNames().get(0);
        League leagueWithUser = league.withUserTeam(userTeamName);
        return Season.started(leagueWithUser);
    }

    private Season seasonWithTheUserCupTurnWaiting() {
        Season season = seasonWithUser();
        LeagueSimulator simulator = LeagueSimulator.standard();
        UserCupMatchFinder finder = UserCupMatchFinder.standard();
        while (!season.isOver() && finder.waitingMatchOf(season).isEmpty()) {
            Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
            ExternalMatchResult goalless = new ExternalMatchResult(userFixture.home(), userFixture.away(), 0, 0);
            simulator.playRound(season, goalless);
        }
        assertThat(finder.waitingMatchOf(season)).isPresent();
        return season;
    }
}
