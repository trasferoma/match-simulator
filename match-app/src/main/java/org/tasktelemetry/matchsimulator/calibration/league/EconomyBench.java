package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

public final class EconomyBench {

    private final EconomyBenchConfig config;
    private final LeagueFactory factory;
    private final LeagueSimulator simulator;
    private final FirstSeasonStarter firstStarter;
    private final NextSeasonStarter nextStarter;
    private final EconomySeasonMeasurer measurer;

    public EconomyBench(EconomyBenchConfig config, LeagueFactory factory, LeagueSimulator simulator,
            FirstSeasonStarter firstStarter, NextSeasonStarter nextStarter, EconomySeasonMeasurer measurer) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.factory = Objects.requireNonNull(factory, "league factory must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.firstStarter = Objects.requireNonNull(firstStarter, "first season starter must not be null");
        this.nextStarter = Objects.requireNonNull(nextStarter, "next season starter must not be null");
        this.measurer = Objects.requireNonNull(measurer, "measurer must not be null");
    }

    public static EconomyBench standard(EconomyBenchConfig config) {
        LeagueFactory factory = LeagueFactory.standard();
        LeagueSimulator simulator = LeagueSimulator.standard();
        FirstSeasonStarter firstStarter = FirstSeasonStarter.standardWithoutMarket();
        NextSeasonStarter nextStarter = NextSeasonStarter.standard();
        EconomySeasonMeasurer measurer = EconomySeasonMeasurer.standard();
        return new EconomyBench(config, factory, simulator, firstStarter, nextStarter, measurer);
    }

    public static void main(String[] arguments) {
        EconomyBenchConfig config = readConfig(arguments);
        EconomyReport report = runInParallel(config);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public static EconomyReport runInParallel(EconomyBenchConfig config) {
        List<CompletableFuture<List<ClubSeasonFigures>>> chains = config.seeds().stream()
                .map(seed -> CompletableFuture.supplyAsync(() -> standard(config).playChain(seed)))
                .toList();
        List<ClubSeasonFigures> figures = chains.stream()
                .map(CompletableFuture::join)
                .flatMap(List::stream)
                .toList();
        return reportOf(config, figures);
    }

    public EconomyReport run() {
        List<ClubSeasonFigures> figures = new ArrayList<>();
        for (long seed : config.seeds()) {
            List<ClubSeasonFigures> chainFigures = playChain(seed);
            figures.addAll(chainFigures);
        }
        return reportOf(config, figures);
    }

    private static EconomyReport reportOf(EconomyBenchConfig config, List<ClubSeasonFigures> figures) {
        return new EconomyReport(figures, config.thresholds(), config.measuredSeason(), config.driftSeasons());
    }

    private List<ClubSeasonFigures> playChain(long seed) {
        League league = factory.create(config.leagueProfile(), seed);
        Season season = firstStarter.start(league);
        List<ClubSeasonFigures> figures = new ArrayList<>();
        for (int seasonNumber = 1; seasonNumber <= config.seasonsPerChain(); seasonNumber++) {
            Map<String, Integer> openingBalances = measurer.openingBalancesOf(season);
            simulator.simulateSeason(season);
            Season next = nextStarter.startNextSeason(season);
            List<ClubSeasonFigures> seasonFigures = measurer.measure(seed, season, openingBalances, next);
            figures.addAll(seasonFigures);
            season = next;
        }
        return figures;
    }

    private static EconomyBenchConfig readConfig(String[] arguments) {
        EconomyBenchConfig defaults = EconomyBenchConfig.defaults();
        if (arguments.length == 0) {
            return defaults;
        }
        int seasonsPerChain = Integer.parseInt(arguments[0]);
        List<Long> seeds = arguments.length > 1 ? seedsFrom(arguments) : defaults.seeds();
        return new EconomyBenchConfig(seasonsPerChain, seasonsPerChain, seeds, defaults.leagueProfile(),
                defaults.thresholds(), defaults.driftSeasons());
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
