package org.tasktelemetry.matchsimulator.calibration.evolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.tasktelemetry.matchsimulator.calibration.SmallLeagueProfile;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;
import org.tasktelemetry.matchsimulator.summary.RatingContribution;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RatingsBenchTest {

    private static final int MINIMUM_PLAYERS_PER_TEAM = 11;

    private final RatingsBenchConfig config = new RatingsBenchConfig(List.of(1L, 2L, 3L, 4L, 5L), 300,
            RatingTargets.defaults());

    private RatingsReport report;

    @BeforeAll
    void playTheSmallSeasons() {
        report = run(config);
    }

    @Test
    void everyRoleHasVotesInsideTheRatingScale() {
        assertThat(report.seasons()).isEqualTo(config.seeds().size());
        assertThat(report.roles()).extracting(RoleRatingStatistics::role).containsExactly(Role.values());
        for (RoleRatingStatistics role : report.roles()) {
            assertThat(role.votes()).isPositive();
            assertThat(role.minimumTenths()).isGreaterThanOrEqualTo(PlayerRating.MIN_RATING_TENTHS);
            assertThat(role.maximumTenths()).isLessThanOrEqualTo(PlayerRating.MAX_RATING_TENTHS);
            assertThat(role.meanTenths()).isBetween((double) role.minimumTenths(), (double) role.maximumTenths());
        }
    }

    @Test
    void thePlayersOfAllTheSeasonsAreCountedByRole() {
        int teamCount = SmallLeagueProfile.TEAMS_PER_GROUP * SmallLeagueProfile.DIVISION_COUNT;
        int players = report.roles().stream()
                .mapToInt(RoleRatingStatistics::players)
                .sum();

        assertThat(players).isGreaterThanOrEqualTo(config.seeds().size() * teamCount * MINIMUM_PLAYERS_PER_TEAM);
        for (RoleRatingStatistics role : report.roles()) {
            assertThat(role.playersWithoutVote()).isBetween(0, role.players());
        }
    }

    @Test
    void theReportBreaksTheVotesDownByContributionForEveryRole() {
        assertThat(report.contributions()).extracting(RoleContributions::role).containsExactly(Role.values());
        for (RoleContributions role : report.contributions()) {
            assertThat(role.playerMatches()).isPositive();
            assertThat(role.averageTenths()).containsKeys(RatingContribution.values());
        }
        assertThat(report.render()).contains("contributi medi").contains("TEAM_RESULT");
    }

    @Test
    void theSameSeedsGiveTheSameReport() {
        String first = report.render();
        String second = run(config).render();

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theReportNamesEveryRoleAndItsCriteria() {
        String text = report.render();

        for (Role role : Role.values()) {
            assertThat(text).contains(role.name());
        }
        assertThat(text).contains("criterio");
    }

    @Test
    void fewerSeasonsThanTheMinimumAreRefused() {
        List<Long> fourSeeds = List.of(1L, 2L, 3L, 4L);
        RatingTargets targets = RatingTargets.defaults();

        assertThatThrownBy(() -> new RatingsBenchConfig(fourSeeds, 300, targets))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 5 seasons");
    }

    private RatingsReport run(RatingsBenchConfig benchConfig) {
        return RatingsBench.standard(benchConfig, SmallLeagueProfile.create()).run();
    }
}
