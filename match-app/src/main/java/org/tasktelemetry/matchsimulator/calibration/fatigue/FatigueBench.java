package org.tasktelemetry.matchsimulator.calibration.fatigue;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.BenchConfig;
import org.tasktelemetry.matchsimulator.calibration.LeagueGenerator;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.StylePrudenceScale;
import org.tasktelemetry.matchsimulator.coach.reading.MatchReader;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;

public final class FatigueBench {

    private final FatigueBenchConfig config;
    private final FatigueMeterConfig meterConfig;
    private final FatigueLeagueSimulation simulation;

    FatigueBench(FatigueBenchConfig config, FatigueMeterConfig meterConfig, FatigueLeagueSimulation simulation) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.meterConfig = Objects.requireNonNull(meterConfig, "meter configuration must not be null");
        this.simulation = Objects.requireNonNull(simulation, "simulation must not be null");
    }

    public static FatigueBench standard(FatigueBenchConfig config) {
        BenchConfig benchConfig = BenchConfig.defaults();
        RoleProfiles profiles = RoleProfiles.defaults();
        LeagueGenerator generator = new LeagueGenerator(benchConfig, profiles);
        MatchPreparation preparation = MatchPreparation.standard();
        EngineConfig engineConfig = EngineConfig.defaults();
        MatchEngine engine = new MatchEngine(engineConfig);
        LiveMatch liveMatch = new LiveMatch(engine);
        FatigueMeterConfig meterConfig = FatigueMeterConfig.defaults();
        StylePrudenceScale styleScale = CoachConfig.defaults().styleScale();
        MatchReader matchReader = new MatchReader(styleScale);
        MatchFatigueReader fatigueReader = new MatchFatigueReader(matchReader, meterConfig);
        FatigueLeagueSimulation simulation = new FatigueLeagueSimulation(config, generator, preparation, liveMatch,
                fatigueReader);
        return new FatigueBench(config, meterConfig, simulation);
    }

    public static void main(String[] arguments) {
        FatigueBenchConfig config = readConfig(arguments);
        FatigueBench bench = standard(config);
        FatigueReport report = bench.run();
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public FatigueReport run() {
        List<MatchFatigue> matches = simulation.simulate();
        FatigueStatistics statistics = new FatigueStatistics(matches, meterConfig);
        return new FatigueReport(config, meterConfig, statistics);
    }

    private static FatigueBenchConfig readConfig(String[] arguments) {
        FatigueBenchConfig defaults = FatigueBenchConfig.defaults();
        int seasons = arguments.length > 0 ? Integer.parseInt(arguments[0]) : defaults.seasons();
        long baseSeed = arguments.length > 1 ? Long.parseLong(arguments[1]) : defaults.baseSeed();
        return new FatigueBenchConfig(seasons, baseSeed);
    }
}
