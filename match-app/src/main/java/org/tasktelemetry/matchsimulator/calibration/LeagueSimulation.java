package org.tasktelemetry.matchsimulator.calibration;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.live.SilentObserver;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

public final class LeagueSimulation {

    private static final String SEED_ALGORITHM = "L64X128MixRandom";
    private static final int SINGLE_THREAD = 1;

    private final BenchConfig config;
    private final LeagueGenerator generator;
    private final MatchPreparation preparation;
    private final LiveMatch liveMatch;
    private final MatchObserver silentObserver;
    private final MatchSummaryCalculator summaryCalculator;
    private final int threads;

    public LeagueSimulation(BenchConfig config, LeagueGenerator generator, MatchPreparation preparation,
            EngineConfig engineConfig) {
        this(config, generator, preparation, currentEngine(engineConfig), SINGLE_THREAD);
    }

    public LeagueSimulation(BenchConfig config, LeagueGenerator generator, MatchPreparation preparation,
            SimulationEngine engine, int threads) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.generator = Objects.requireNonNull(generator, "generator must not be null");
        this.preparation = Objects.requireNonNull(preparation, "match preparation must not be null");
        Objects.requireNonNull(engine, "engine must not be null");
        if (threads < 1) {
            throw new IllegalArgumentException("threads must be at least 1, was " + threads);
        }
        this.threads = threads;
        this.liveMatch = new LiveMatch(engine);
        this.silentObserver = new SilentObserver();
        this.summaryCalculator = new MatchSummaryCalculator();
    }

    public List<PlayedMatch> simulate() {
        List<Fixture> fixtures = drawFixtures();
        return playAll(fixtures);
    }

    private static SimulationEngine currentEngine(EngineConfig engineConfig) {
        Objects.requireNonNull(engineConfig, "engine configuration must not be null");
        return new MatchEngine(engineConfig);
    }

    private List<Fixture> drawFixtures() {
        RandomGenerator seeds = newSeedSequence();
        List<Fixture> fixtures = new ArrayList<>();
        for (int season = 0; season < config.seasons(); season++) {
            List<Fixture> seasonFixtures = drawSeason(seeds);
            fixtures.addAll(seasonFixtures);
        }
        return fixtures;
    }

    private RandomGenerator newSeedSequence() {
        RandomGeneratorFactory<RandomGenerator> factory = RandomGeneratorFactory.of(SEED_ALGORITHM);
        return factory.create(config.baseSeed());
    }

    private List<Fixture> drawSeason(RandomGenerator seeds) {
        long leagueSeed = seeds.nextLong();
        List<Squad> squads = generator.generate(leagueSeed);
        List<Fixture> fixtures = new ArrayList<>();
        for (Squad home : squads) {
            for (Squad away : squads) {
                if (home != away) {
                    long matchSeed = seeds.nextLong();
                    Fixture fixture = new Fixture(home, away, matchSeed);
                    fixtures.add(fixture);
                }
            }
        }
        return fixtures;
    }

    private List<PlayedMatch> playAll(List<Fixture> fixtures) {
        List<Callable<PlayedMatch>> tasks = fixtures.stream()
                .map(this::taskOf)
                .toList();
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<PlayedMatch>> futures = pool.invokeAll(tasks);
            return futures.stream()
                    .map(LeagueSimulation::resultOf)
                    .toList();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("the league simulation was interrupted", exception);
        }
    }

    private Callable<PlayedMatch> taskOf(Fixture fixture) {
        return () -> playMatch(fixture);
    }

    private static PlayedMatch resultOf(Future<PlayedMatch> future) {
        try {
            return future.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("the league simulation was interrupted", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException("a league match failed", exception.getCause());
        }
    }

    private PlayedMatch playMatch(Fixture fixture) {
        Squad home = fixture.home();
        Squad away = fixture.away();
        PreparedMatch prepared = preparation.prepare(home, away);
        List<MatchEvent> events = liveMatch.play(prepared, fixture.seed(), silentObserver);
        MatchSummary summary = summaryCalculator.summarize(events);
        VoluntaryInterventions interventions = VoluntaryInterventions.from(events);
        PassTally homePasses = PassTally.of(events, MatchSide.HOME);
        PassTally awayPasses = PassTally.of(events, MatchSide.AWAY);
        return new PlayedMatch(home.name(), away.name(), summary, interventions, homePasses, awayPasses);
    }

    private record Fixture(Squad home, Squad away, long seed) {
    }
}
