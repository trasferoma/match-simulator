package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

public final class MarketBench {

    private static final int FIRST_SEASON = 1;

    private final MarketBenchConfig config;
    private final LeagueFactory factory;
    private final LeagueSimulator simulator;
    private final Map<MarketBranch, FirstSeasonStarter> firstStarters;
    private final NextSeasonStarter nextStarter;
    private final MarketSeasonMeasurer measurer;

    public MarketBench(MarketBenchConfig config, LeagueFactory factory, LeagueSimulator simulator,
            Map<MarketBranch, FirstSeasonStarter> firstStarters, NextSeasonStarter nextStarter,
            MarketSeasonMeasurer measurer) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.factory = Objects.requireNonNull(factory, "league factory must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.firstStarters = Objects.requireNonNull(firstStarters, "first season starters must not be null");
        this.nextStarter = Objects.requireNonNull(nextStarter, "next season starter must not be null");
        this.measurer = Objects.requireNonNull(measurer, "measurer must not be null");
    }

    public static MarketBench standard(MarketBenchConfig config) {
        LeagueFactory factory = LeagueFactory.standard();
        LeagueSimulator simulator = LeagueSimulator.standard();
        Map<MarketBranch, FirstSeasonStarter> firstStarters = standardFirstStarters();
        NextSeasonStarter nextStarter = NextSeasonStarter.standard();
        MarketSeasonMeasurer measurer = MarketSeasonMeasurer.standard();
        return new MarketBench(config, factory, simulator, firstStarters, nextStarter, measurer);
    }

    public static void main(String[] arguments) {
        MarketBenchConfig config = readConfig(arguments);
        MarketReport report = runInParallel(config);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public static MarketReport runInParallel(MarketBenchConfig config) {
        List<CompletableFuture<List<MarketSeasonFigures>>> withMarketChains = startChains(config,
                MarketBranch.WITH_MARKET);
        List<CompletableFuture<List<MarketSeasonFigures>>> withoutMarketChains = startChains(config,
                MarketBranch.WITHOUT_MARKET);
        List<MarketSeasonFigures> withMarket = joinAll(withMarketChains);
        List<MarketSeasonFigures> withoutMarket = joinAll(withoutMarketChains);
        return reportOf(config, withMarket, withoutMarket);
    }

    public MarketReport run() {
        List<MarketSeasonFigures> withMarket = playChains(MarketBranch.WITH_MARKET);
        List<MarketSeasonFigures> withoutMarket = playChains(MarketBranch.WITHOUT_MARKET);
        return reportOf(config, withMarket, withoutMarket);
    }

    private static Map<MarketBranch, FirstSeasonStarter> standardFirstStarters() {
        Map<MarketBranch, FirstSeasonStarter> starters = new EnumMap<>(MarketBranch.class);
        FirstSeasonStarter withMarket = FirstSeasonStarter.standard();
        FirstSeasonStarter withoutMarket = FirstSeasonStarter.standardWithoutMarket();
        starters.put(MarketBranch.WITH_MARKET, withMarket);
        starters.put(MarketBranch.WITHOUT_MARKET, withoutMarket);
        return starters;
    }

    private static List<CompletableFuture<List<MarketSeasonFigures>>> startChains(MarketBenchConfig config,
            MarketBranch branch) {
        return config.seeds().stream()
                .map(seed -> CompletableFuture.supplyAsync(() -> standard(config).playChain(seed, branch)))
                .toList();
    }

    private static List<MarketSeasonFigures> joinAll(List<CompletableFuture<List<MarketSeasonFigures>>> chains) {
        return chains.stream()
                .map(CompletableFuture::join)
                .flatMap(List::stream)
                .toList();
    }

    private static MarketReport reportOf(MarketBenchConfig config, List<MarketSeasonFigures> withMarket,
            List<MarketSeasonFigures> withoutMarket) {
        return new MarketReport(withMarket, withoutMarket, config.thresholds(), config.measuredSeason(),
                config.wealthGroupPercent());
    }

    private List<MarketSeasonFigures> playChains(MarketBranch branch) {
        List<MarketSeasonFigures> figures = new ArrayList<>();
        for (long seed : config.seeds()) {
            List<MarketSeasonFigures> chainFigures = playChain(seed, branch);
            figures.addAll(chainFigures);
        }
        return figures;
    }

    private List<MarketSeasonFigures> playChain(long seed, MarketBranch branch) {
        Season season = startFirstSeason(seed, branch);
        List<MarketSeasonFigures> figures = new ArrayList<>();
        Set<String> promoted = Set.of();
        for (int seasonNumber = FIRST_SEASON; seasonNumber <= config.seasonsPerChain(); seasonNumber++) {
            SeasonObservation observed = playSeason(season);
            Season next = startNextSeason(season);
            MarketSeasonFigures seasonFigures = measureSeason(seed, season, observed, next, promoted);
            figures.add(seasonFigures);
            promoted = seasonFigures.promotedTeams();
            season = next;
        }
        return figures;
    }

    private Season startFirstSeason(long seed, MarketBranch branch) {
        League league = factory.create(config.leagueProfile(), seed);
        FirstSeasonStarter firstStarter = firstStarters.get(branch);
        return firstStarter.start(league);
    }

    private Season startNextSeason(Season season) {
        return nextStarter.startNextSeason(season);
    }

    private MarketSeasonFigures measureSeason(long seed, Season season, SeasonObservation observed, Season next,
            Set<String> promoted) {
        return measurer.measure(seed, season, observed, next, promoted);
    }

    private SeasonObservation playSeason(Season season) {
        SeasonObserver observer = measurer.startObserving(season);
        while (!season.isOver()) {
            simulator.simulateRound(season);
            observer.afterRound(season);
        }
        return observer.result();
    }

    private static MarketBenchConfig readConfig(String[] arguments) {
        MarketBenchConfig defaults = MarketBenchConfig.defaults();
        if (arguments.length == 0) {
            return defaults;
        }
        int seasonsPerChain = Integer.parseInt(arguments[0]);
        List<Long> seeds = arguments.length > 1 ? seedsFrom(arguments) : defaults.seeds();
        return new MarketBenchConfig(seasonsPerChain, seasonsPerChain, seeds, defaults.leagueProfile(),
                defaults.thresholds(), defaults.wealthGroupPercent());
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
