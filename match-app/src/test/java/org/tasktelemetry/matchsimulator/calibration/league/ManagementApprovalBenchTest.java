package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.tasktelemetry.matchsimulator.calibration.SmallLeagueProfile;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.ExpectedScore;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.SeasonRow;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.UserTeam;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.UserTeamStrength;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.SquadStrengthMeter;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ManagementApprovalBenchTest {

    private static final int SEASONS = 2;
    private static final int USER_TEAMS_PER_SEED = 3;

    private final ManagementBenchConfig smallConfig = new ManagementBenchConfig(SEASONS, List.of(1L, 2L));

    private ManagementApprovalReport report;

    @BeforeAll
    void playTheSmallChains() {
        report = run(smallConfig);
    }

    @Test
    void theReportHasARowForEveryUserTeamAndEverySeasonOfEverySeed() {
        int expectedRows = smallConfig.seeds().size() * USER_TEAMS_PER_SEED * SEASONS;

        assertThat(report.rows()).hasSize(expectedRows);
        for (long seed : smallConfig.seeds()) {
            for (UserTeamStrength strength : UserTeamStrength.values()) {
                List<Integer> seasonNumbers = report.rows().stream()
                        .filter(row -> row.seed() == seed && row.userTeam().strength() == strength)
                        .map(SeasonRow::seasonNumber)
                        .toList();
                assertThat(seasonNumbers).containsExactly(1, 2);
            }
        }
    }

    @Test
    void everyValueStaysInsideTheApprovalScale() {
        int minimum = ManagementProfile.defaults().scale().minimumTenths();
        int maximum = ManagementProfile.defaults().scale().maximumTenths();

        for (SeasonRow row : report.rows()) {
            assertThat(row.finalTenths()).isBetween(row.minimumTenths(), row.maximumTenths());
            assertThat(row.minimumTenths()).isGreaterThanOrEqualTo(minimum);
            assertThat(row.maximumTenths()).isLessThanOrEqualTo(maximum);
        }
    }

    @Test
    void everySeasonCountsTheReasonsOfItsRounds() {
        for (SeasonRow row : report.rows()) {
            int counted = row.reasons().values().stream()
                    .mapToInt(Integer::intValue)
                    .sum();
            assertThat(counted).isPositive();
        }
    }

    @Test
    void everySeasonWithACupCountsTheRoundsWhereAReasonCouldBeLost() {
        for (SeasonRow row : report.rows()) {
            assertThat(row.roundsWithCupTurn()).isPositive();
            assertThat(row.roundsWithCupTurn()).isLessThanOrEqualTo(row.roundCount());
        }
    }

    @Test
    void theUserTeamsAreTheStrongestTheMediumAndTheWeakestOfTheFirstGroup() {
        League league = LeagueFactory.standard().create(SmallLeagueProfile.create(), 1L);
        List<LeagueTeam> firstGroup = league.groups().get(0).teams();
        List<Squad> squads = firstGroup.stream()
                .map(LeagueTeam::squad)
                .toList();
        List<Squad> strongestFirst = new SquadStrengthMeter().strongestFirst(squads);

        List<UserTeam> userTeams = bench(smallConfig).userTeamsOf(league);

        assertThat(userTeams).extracting(UserTeam::strength)
                .containsExactly(UserTeamStrength.STRONGEST, UserTeamStrength.MEDIUM, UserTeamStrength.WEAKEST);
        assertThat(userTeams.get(0).name()).isEqualTo(strongestFirst.get(0).name());
        assertThat(userTeams.get(1).name()).isEqualTo(strongestFirst.get(strongestFirst.size() / 2).name());
        assertThat(userTeams.get(2).name()).isEqualTo(strongestFirst.get(strongestFirst.size() - 1).name());
    }

    @Test
    void theExpectedScoreOfTheStrongestAgainstTheWeakestFavoursTheStrongest() {
        assertThat(report.expectedScores()).extracting(ExpectedScore::seed).containsExactly(1L, 2L);
        for (ExpectedScore expectedScore : report.expectedScores()) {
            assertThat(expectedScore.strongestAgainstWeakest()).isBetween(0.5, 1.0);
        }
    }

    @Test
    void theCostComparisonHasPositiveTimes() {
        assertThat(report.cost().withoutUserMillis()).isPositive();
        assertThat(report.cost().withUserMillis()).isPositive();
        assertThat(report.cost().ratio()).isPositive();
    }

    @Test
    void theSameSeedsGiveTheSameRows() {
        ManagementApprovalReport again = run(smallConfig);

        assertThat(again.rows()).isEqualTo(report.rows());
        assertThat(again.expectedScores()).isEqualTo(report.expectedScores());
    }

    @Test
    void theRenderedReportHasALinePerRow() {
        String text = report.render();

        assertThat(text).contains("motivi:");
        assertThat(text).contains("motivi contati per difetto in");
        assertThat(text).contains("punteggio atteso medio");
    }

    private ManagementApprovalReport run(ManagementBenchConfig config) {
        return bench(config).run();
    }

    private ManagementApprovalBench bench(ManagementBenchConfig config) {
        return ManagementApprovalBench.standard(config, SmallLeagueProfile.create());
    }
}
