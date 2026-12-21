package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import org.tasktelemetry.matchsimulator.calibration.league.FreeAgentQualityObserver.Observation;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;

public final class FreeAgentQualityBench {

    private static final int FIRST_SEASON = 1;

    private final MarketBenchConfig config;
    private final LeagueFactory factory;
    private final LeagueSimulator simulator;
    private final FirstSeasonStarter firstStarter;
    private final NextSeasonStarter nextStarter;
    private final PlayerValuer valuer;

    public FreeAgentQualityBench(MarketBenchConfig config, LeagueFactory factory, LeagueSimulator simulator,
            FirstSeasonStarter firstStarter, NextSeasonStarter nextStarter, PlayerValuer valuer) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.factory = Objects.requireNonNull(factory, "league factory must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.firstStarter = Objects.requireNonNull(firstStarter, "first season starter must not be null");
        this.nextStarter = Objects.requireNonNull(nextStarter, "next season starter must not be null");
        this.valuer = Objects.requireNonNull(valuer, "player valuer must not be null");
    }

    public static FreeAgentQualityBench standard(MarketBenchConfig config, FreeAgentQualityBranch branch) {
        MarketProfile marketProfile = branch.profile();
        LeagueFactory factory = LeagueFactory.standard();
        LeagueSimulator simulator = LeagueSimulator.standard(marketProfile);
        FirstSeasonStarter firstStarter = FirstSeasonStarter.standard(marketProfile);
        NextSeasonStarter nextStarter = NextSeasonStarter.standard(marketProfile);
        PlayerValuer valuer = standardValuer();
        return new FreeAgentQualityBench(config, factory, simulator, firstStarter, nextStarter, valuer);
    }

    public static void main(String[] arguments) {
        MarketBenchConfig config = readConfig(arguments);
        FreeAgentQualityReport report = runInParallel(config);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public static FreeAgentQualityReport runInParallel(MarketBenchConfig config) {
        Map<FreeAgentQualityBranch, List<CompletableFuture<List<Observation>>>> started = new EnumMap<>(
                FreeAgentQualityBranch.class);
        for (FreeAgentQualityBranch branch : FreeAgentQualityBranch.values()) {
            List<CompletableFuture<List<Observation>>> chains = startChains(config, branch);
            started.put(branch, chains);
        }
        Map<FreeAgentQualityBranch, List<Observation>> observations = new EnumMap<>(FreeAgentQualityBranch.class);
        for (FreeAgentQualityBranch branch : FreeAgentQualityBranch.values()) {
            List<CompletableFuture<List<Observation>>> chains = started.get(branch);
            List<Observation> joined = joinAll(chains);
            observations.put(branch, joined);
        }
        return new FreeAgentQualityReport(observations);
    }

    public static FreeAgentQualityReport run(MarketBenchConfig config) {
        Map<FreeAgentQualityBranch, List<Observation>> observations = new EnumMap<>(FreeAgentQualityBranch.class);
        for (FreeAgentQualityBranch branch : FreeAgentQualityBranch.values()) {
            FreeAgentQualityBench bench = standard(config, branch);
            List<Observation> played = bench.playChains();
            observations.put(branch, played);
        }
        return new FreeAgentQualityReport(observations);
    }

    private static List<CompletableFuture<List<Observation>>> startChains(MarketBenchConfig config,
            FreeAgentQualityBranch branch) {
        return config.seeds().stream()
                .map(seed -> CompletableFuture.supplyAsync(() -> standard(config, branch).playChain(seed)))
                .toList();
    }

    private static List<Observation> joinAll(List<CompletableFuture<List<Observation>>> chains) {
        return chains.stream()
                .map(CompletableFuture::join)
                .flatMap(List::stream)
                .toList();
    }

    static PlayerValuer standardValuer() {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        return PlayerValuer.of(economyProfile.value(), scale);
    }

    private List<Observation> playChains() {
        List<Observation> observations = new ArrayList<>();
        for (long seed : config.seeds()) {
            List<Observation> chainObservations = playChain(seed);
            observations.addAll(chainObservations);
        }
        return observations;
    }

    List<Observation> playChain(long seed) {
        League league = factory.create(config.leagueProfile(), seed);
        Season season = firstStarter.start(league);
        List<Observation> observations = new ArrayList<>();
        for (int seasonNumber = FIRST_SEASON; seasonNumber <= config.seasonsPerChain(); seasonNumber++) {
            Observation observation = playSeason(season);
            observations.add(observation);
            season = nextStarter.startNextSeason(season);
        }
        return observations;
    }

    private Observation playSeason(Season season) {
        FreeAgentQualityObserver observer = FreeAgentQualityObserver.start(season, valuer);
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
