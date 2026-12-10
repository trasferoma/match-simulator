package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.management.SquadStrengthMeter;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.MovementPlanner;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

public final class SeasonStructureBench {

    private final SeasonStructureConfig config;
    private final LeagueFactory factory;
    private final LeagueProfile profile;
    private final LeagueSimulator simulator;
    private final NextSeasonStarter starter;
    private final SeasonSummarizer summarizer;
    private final CupCostMeter costMeter;

    public SeasonStructureBench(SeasonStructureConfig config, LeagueFactory factory, LeagueProfile profile,
            LeagueSimulator simulator, NextSeasonStarter starter, SeasonSummarizer summarizer,
            CupCostMeter costMeter) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.factory = Objects.requireNonNull(factory, "league factory must not be null");
        this.profile = Objects.requireNonNull(profile, "league profile must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.starter = Objects.requireNonNull(starter, "next season starter must not be null");
        this.summarizer = Objects.requireNonNull(summarizer, "summarizer must not be null");
        this.costMeter = Objects.requireNonNull(costMeter, "cost meter must not be null");
    }

    public static SeasonStructureBench standard(SeasonStructureConfig config) {
        LeagueProfile profile = LeagueProfile.defaults();
        return standard(config, profile);
    }

    public static SeasonStructureBench standard(SeasonStructureConfig config, LeagueProfile profile) {
        LeagueFactory factory = LeagueFactory.standard();
        LeagueSimulator simulator = LeagueSimulator.standard();
        NextSeasonStarter starter = NextSeasonStarter.standard();
        MovementPlanner movementPlanner = new MovementPlanner();
        SquadStrengthMeter strengthMeter = new SquadStrengthMeter();
        EvolutionMeasurer evolutionMeasurer = EvolutionMeasurer.forProfile(profile);
        SeasonSummarizer summarizer = new SeasonSummarizer(movementPlanner, strengthMeter, evolutionMeasurer);
        CupCostMeter costMeter = CupCostMeter.standard();
        return new SeasonStructureBench(config, factory, profile, simulator, starter, summarizer, costMeter);
    }

    public static void main(String[] arguments) {
        SeasonStructureConfig config = readConfig(arguments);
        SeasonStructureBench bench = standard(config);
        SeasonStructureReport report = bench.run();
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public SeasonStructureReport run() {
        List<SeasonChain> chains = new ArrayList<>();
        for (long seed : config.seeds()) {
            SeasonChain chain = playChain(seed);
            chains.add(chain);
        }
        long timingSeed = config.seeds().get(0);
        League timingLeague = factory.create(profile, timingSeed);
        CupCostComparison cost = costMeter.measure(timingLeague);
        return new SeasonStructureReport(chains, cost);
    }

    private SeasonChain playChain(long seed) {
        League league = factory.create(profile, seed);
        Season season = Season.started(league);
        List<SeasonSummary> summaries = new ArrayList<>();
        List<EvolutionMeasure> evolutions = new ArrayList<>();
        for (int seasonNumber = 1; seasonNumber <= config.seasonsPerChain(); seasonNumber++) {
            simulator.simulateSeason(season);
            SeasonSummary summary = summarizer.summarize(seasonNumber, season);
            summaries.add(summary);
            Season next = starter.startNextSeason(season);
            EvolutionMeasure evolution = summarizer.measureEvolution(seasonNumber, season, next);
            evolutions.add(evolution);
            season = next;
        }
        return new SeasonChain(seed, summaries, evolutions);
    }

    private static SeasonStructureConfig readConfig(String[] arguments) {
        SeasonStructureConfig defaults = SeasonStructureConfig.defaults();
        int seasonsPerChain = arguments.length > 0 ? Integer.parseInt(arguments[0]) : defaults.seasonsPerChain();
        List<Long> seeds = arguments.length > 1 ? seedsFrom(arguments) : defaults.seeds();
        return new SeasonStructureConfig(seasonsPerChain, seeds);
    }

    private static List<Long> seedsFrom(String[] arguments) {
        List<Long> seeds = new ArrayList<>();
        for (int index = 1; index < arguments.length; index++) {
            long seed = Long.parseLong(arguments[index]);
            seeds.add(seed);
        }
        return seeds;
    }
}
