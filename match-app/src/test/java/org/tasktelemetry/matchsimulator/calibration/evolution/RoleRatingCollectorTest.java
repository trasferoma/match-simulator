package org.tasktelemetry.matchsimulator.calibration.evolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

class RoleRatingCollectorTest {

    private static final int FULL_SEASON_MINUTES = 900;
    private static final int FEW_MINUTES = 100;

    private final RatingsBenchConfig config = RatingsBenchConfig.defaults();
    private final RoleRatingCollector collector = new RoleRatingCollector(config);

    @Test
    void meanDeviationMinimumAndMaximumAreComputedOnTheVotesOfTheRole() {
        collector.addVote(Role.GOALKEEPER, 60);
        collector.addVote(Role.GOALKEEPER, 60);
        collector.addVote(Role.GOALKEEPER, 70);

        RoleRatingStatistics goalkeepers = statisticsOf(Role.GOALKEEPER);

        assertThat(goalkeepers.votes()).isEqualTo(3);
        assertThat(goalkeepers.meanTenths()).isCloseTo(63.333, within(0.001));
        assertThat(goalkeepers.deviationTenths()).isCloseTo(4.714, within(0.001));
        assertThat(goalkeepers.minimumTenths()).isEqualTo(60);
        assertThat(goalkeepers.maximumTenths()).isEqualTo(70);
        assertThat(goalkeepers.shareInRange()).isEqualTo(1.0);
    }

    @Test
    void votesOutsideTheRangeLowerTheShareInRange() {
        collector.addVote(Role.FORWARD, 40);
        collector.addVote(Role.FORWARD, 60);
        collector.addVote(Role.FORWARD, 90);
        collector.addVote(Role.FORWARD, 70);

        RoleRatingStatistics forwards = statisticsOf(Role.FORWARD);

        assertThat(forwards.shareInRange()).isEqualTo(0.5);
        assertThat(forwards.minimumTenths()).isEqualTo(40);
        assertThat(forwards.maximumTenths()).isEqualTo(90);
    }

    @Test
    void playersWithoutAVoteAreCountedForTheirRoleOnly() {
        collector.addPlayerWithoutVote(Role.DEFENDER);
        collector.addPlayerWithVote(Role.DEFENDER, 50.0, seasonOf(FULL_SEASON_MINUTES, 60));
        collector.addPlayerWithoutVote(Role.MIDFIELDER);

        RoleRatingStatistics defenders = statisticsOf(Role.DEFENDER);
        RoleRatingStatistics midfielders = statisticsOf(Role.MIDFIELDER);

        assertThat(defenders.players()).isEqualTo(2);
        assertThat(defenders.shareWithoutVote()).isEqualTo(0.5);
        assertThat(midfielders.shareWithoutVote()).isEqualTo(1.0);
    }

    @Test
    void theCorrelationUsesOnlyPlayersWithEnoughMinutes() {
        collector.addPlayerWithVote(Role.MIDFIELDER, 50.0, seasonOf(FULL_SEASON_MINUTES, 55));
        collector.addPlayerWithVote(Role.MIDFIELDER, 60.0, seasonOf(FULL_SEASON_MINUTES, 60));
        collector.addPlayerWithVote(Role.MIDFIELDER, 70.0, seasonOf(FULL_SEASON_MINUTES, 65));
        collector.addPlayerWithVote(Role.MIDFIELDER, 90.0, seasonOf(FEW_MINUTES, 30));

        RoleRatingStatistics midfielders = statisticsOf(Role.MIDFIELDER);

        assertThat(midfielders.players()).isEqualTo(4);
        assertThat(midfielders.correlatedPlayers()).isEqualTo(3);
        assertThat(midfielders.correlation()).isCloseTo(1.0, within(1e-9));
    }

    @Test
    void aRoleWithoutDataHasNoCorrelationAndEmptyStatistics() {
        RoleRatingStatistics forwards = statisticsOf(Role.FORWARD);

        assertThat(forwards.hasCorrelation()).isFalse();
        assertThat(forwards.votes()).isZero();
        assertThat(forwards.minimumTenths()).isZero();
        assertThat(forwards.maximumTenths()).isZero();
    }

    @Test
    void theStatisticsCoverEveryRoleInTheOrderOfTheEnum() {
        List<Role> roles = collector.statistics().stream()
                .map(RoleRatingStatistics::role)
                .toList();

        assertThat(roles).containsExactly(Role.values());
    }

    private RoleRatingStatistics statisticsOf(Role role) {
        return collector.statistics().stream()
                .filter(statistics -> statistics.role() == role)
                .findFirst()
                .orElseThrow();
    }

    private SeasonPerformance seasonOf(int minutes, int averageTenths) {
        long ratingMinutes = (long) averageTenths * minutes;
        return new SeasonPerformance(10, minutes, ratingMinutes);
    }
}
