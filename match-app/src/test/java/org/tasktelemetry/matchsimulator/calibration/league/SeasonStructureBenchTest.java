package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.tasktelemetry.matchsimulator.calibration.SmallLeagueProfile;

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
