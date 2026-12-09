package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.tasktelemetry.matchsimulator.calibration.SmallLeagueProfile;
import org.tasktelemetry.matchsimulator.engine.team.Player;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SeasonStructureBenchTest {

    private static final int SEASONS = 2;
    private static final int TEAM_COUNT = SmallLeagueProfile.TEAMS_PER_GROUP * SmallLeagueProfile.DIVISION_COUNT;
    private static final int MOVEMENTS_PER_BORDER = 2;
    private static final int BORDER_COUNT = SmallLeagueProfile.DIVISION_COUNT - 1;

    private final SeasonStructureConfig smallConfig = new SeasonStructureConfig(SEASONS, List.of(1L, 2L));

    private SeasonStructureReport report;

    @BeforeAll
    void playTheSmallChains() {
        report = run(smallConfig);
    }

    @Test
    void everySeasonOfEveryChainIsPlayedAndClosedWithItsCup() {
        assertThat(report.chains()).hasSize(2);
        for (SeasonChain chain : report.chains()) {
            assertThat(chain.seasons()).hasSize(SEASONS);
            for (SeasonSummary season : chain.seasons()) {
                assertThat(season.cupWinner()).isNotBlank();
                assertThat(season.cupTies()).isEqualTo(TEAM_COUNT - 1);
                assertThat(season.extraTimeTies() + season.penaltyTies()).isLessThanOrEqualTo(season.cupTies());
            }
        }
    }

    @Test
    void everySeasonMovesTheSameNumberOfTeamsUpAndDown() {
        int expected = MOVEMENTS_PER_BORDER * BORDER_COUNT;
        for (SeasonChain chain : report.chains()) {
            for (SeasonSummary season : chain.seasons()) {
                assertThat(season.promoted()).isEqualTo(expected);
                assertThat(season.relegated()).isEqualTo(expected);
                assertThat(season.divisionStrengths()).hasSize(SmallLeagueProfile.DIVISION_COUNT);
            }
        }
    }

    @Test
    void everySeasonOfAChainStartsFromANewLeagueSeed() {
        for (SeasonChain chain : report.chains()) {
            long distinctSeeds = chain.seasons().stream()
                    .map(SeasonSummary::leagueSeed)
                    .distinct()
                    .count();
            assertThat(distinctSeeds).isEqualTo(SEASONS);
        }
    }

    @Test
    void theStrongestSquadsInTheTopDivisionNeverExceedItsSize() {
        for (SeasonChain chain : report.chains()) {
            for (SeasonSummary season : chain.seasons()) {
                assertThat(season.strongestSquadCount()).isEqualTo(SmallLeagueProfile.TEAMS_PER_GROUP);
                assertThat(season.strongestInTopDivision()).isBetween(0, season.strongestSquadCount());
            }
        }
    }

    @Test
    void theSameSeedsGiveTheSameChains() {
        String first = renderChains(report);
        String second = renderChains(run(smallConfig));

        assertThat(first).isEqualTo(second);
    }

    @Test
    void everySeasonHasItsEvolutionMeasure() {
        for (SeasonChain chain : report.chains()) {
            assertThat(chain.evolutions()).hasSize(SEASONS);
            for (EvolutionMeasure evolution : chain.evolutions()) {
                assertThat(evolution.meanAge()).isBetween((double) Player.MIN_AGE, (double) Player.MAX_AGE);
                assertThat(evolution.valueDeviation()).isPositive();
                assertThat(evolution.fiveStarShare()).isBetween(0.0, 1.0);
                assertThat(evolution.clippedShare()).isBetween(0.0, 1.0);
            }
        }
    }

    @Test
    void everyRosterKeepsItsSizeSoEveryRetiredPlayerHasANewcomer() {
        for (SeasonChain chain : report.chains()) {
            for (EvolutionMeasure evolution : chain.evolutions()) {
                assertThat(evolution.arrived()).isEqualTo(evolution.retired());
            }
        }
    }

    @Test
    void theReportJudgesTheStopCriteria() {
        List<CriterionOutcome> outcomes = report.stopCriteria();

        assertThat(outcomes).hasSize(2);
        assertThat(report.render()).contains("criterio di arresto");
    }

    @Test
    void theCostComparisonHasPositiveTimes() {
        CupCostComparison cost = report.cost();

        assertThat(cost.withoutCupMillis()).isPositive();
        assertThat(cost.withCupMillis()).isPositive();
        assertThat(cost.ratio()).isPositive();
    }

    private String renderChains(SeasonStructureReport report) {
        return report.chains().stream()
                .map(SeasonChain::render)
                .reduce("", String::concat);
    }

    private SeasonStructureReport run(SeasonStructureConfig config) {
        return SeasonStructureBench.standard(config, SmallLeagueProfile.create()).run();
    }
}
