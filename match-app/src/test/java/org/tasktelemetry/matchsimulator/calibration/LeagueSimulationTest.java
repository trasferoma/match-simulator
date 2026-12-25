package org.tasktelemetry.matchsimulator.calibration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;

class LeagueSimulationTest {

    private final BenchConfig smallLeague = new BenchConfig(4, 55, 80, 2, 42L, 3, 3.0, 50);

    @Test
    void everyTeamPlaysEveryOtherTeamAtHomeAndAwayInEverySeason() {
        List<PlayedMatch> played = simulation(smallLeague).simulate();

        assertThat(played).hasSize(2 * 4 * 3);
        assertThat(played).noneMatch(match -> match.homeName().equals(match.awayName()));
    }

    @Test
    void theSameBaseSeedGivesTheSameLeague() {
        List<PlayedMatch> first = simulation(smallLeague).simulate();
        List<PlayedMatch> second = simulation(smallLeague).simulate();

        assertThat(first).isEqualTo(second);
    }

    @Test
    void anotherBaseSeedGivesAnotherLeague() {
        BenchConfig otherSeed = new BenchConfig(4, 55, 80, 2, 43L, 3, 3.0, 50);

        List<PlayedMatch> first = simulation(smallLeague).simulate();
        List<PlayedMatch> second = simulation(otherSeed).simulate();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void theNumberOfThreadsDoesNotChangeTheLeague() {
        List<PlayedMatch> oneThread = simulation(smallLeague).simulate();
        List<PlayedMatch> fourThreads = simulationOnThreads(smallLeague, 4).simulate();

        assertThat(fourThreads).isEqualTo(oneThread);
    }

    private LeagueSimulation simulationOnThreads(BenchConfig config, int threads) {
        LeagueGenerator generator = new LeagueGenerator(config, RoleProfiles.defaults());
        MatchPreparation preparation = MatchPreparation.standard();
        MatchEngine engine = new MatchEngine(EngineConfig.defaults());
        return new LeagueSimulation(config, generator, preparation, engine, threads);
    }

    private LeagueSimulation simulation(BenchConfig config) {
        LeagueGenerator generator = new LeagueGenerator(config, RoleProfiles.defaults());
        MatchPreparation preparation = MatchPreparation.standard();
        return new LeagueSimulation(config, generator, preparation, EngineConfig.defaults());
    }
}
