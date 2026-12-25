package org.tasktelemetry.matchsimulator.calibration;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.agents.EngineChoice;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;

public final class CalibrationBench {

    private static final String DEFAULT_DIRECTORY = "data/calibration";
    private static final String SEASONS_OPTION = "--seasons=";
    private static final String THREADS_OPTION = "--threads=";
    private static final String OPTION_PREFIX = "--";
    private static final int DEFAULT_THREADS = 1;

    private final CalibrationTargetsReader reader;
    private final LeagueSimulation simulation;
    private final LeagueMetrics metrics;
    private final EngineChoice engine;

    public CalibrationBench(CalibrationTargetsReader reader, LeagueSimulation simulation, LeagueMetrics metrics,
            EngineChoice engine) {
        this.reader = Objects.requireNonNull(reader, "reader must not be null");
        this.simulation = Objects.requireNonNull(simulation, "simulation must not be null");
        this.metrics = Objects.requireNonNull(metrics, "metrics must not be null");
        this.engine = Objects.requireNonNull(engine, "engine must not be null");
    }

    public static CalibrationBench standard() {
        BenchConfig config = BenchConfig.defaults();
        return standard(config, EngineChoice.CURRENT, DEFAULT_THREADS);
    }

    private static CalibrationBench standard(BenchConfig config, EngineChoice choice, int threads) {
        RoleProfiles profiles = RoleProfiles.defaults();
        LeagueGenerator generator = new LeagueGenerator(config, profiles);
        EngineConfig engineConfig = EngineConfig.defaults();
        CalibrationTargetsReader reader = new CalibrationTargetsReader(config);
        MatchPreparation preparation = MatchPreparation.standard();
        SimulationEngine engine = choice.create(engineConfig);
        LeagueSimulation simulation = new LeagueSimulation(config, generator, preparation, engine, threads);
        LeagueMetrics metrics = new LeagueMetrics();
        return new CalibrationBench(reader, simulation, metrics, choice);
    }

    public static void main(String[] arguments) {
        Options options = Options.parse(arguments);
        BenchConfig config = configLasting(options.seasons());
        CalibrationBench bench = standard(config, options.engine(), options.threads());
        CalibrationReport report = bench.run(options.directory());
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        String text = report.render();
        output.print(text);
    }

    public CalibrationReport run(Path directory) {
        CalibrationTargets targets = readTargets(directory);
        List<PlayedMatch> matches = simulateLeague();
        MeasuredLeague league = measureLeague(matches);
        return compareWithTargets(league, targets);
    }

    private CalibrationTargets readTargets(Path directory) {
        return reader.read(directory);
    }

    private List<PlayedMatch> simulateLeague() {
        return simulation.simulate();
    }

    private MeasuredLeague measureLeague(List<PlayedMatch> matches) {
        return metrics.measure(matches);
    }

    private CalibrationReport compareWithTargets(MeasuredLeague league, CalibrationTargets targets) {
        return CalibrationReport.compare(league, targets, engine);
    }

    private static BenchConfig configLasting(int seasons) {
        BenchConfig defaults = BenchConfig.defaults();
        return new BenchConfig(defaults.teamCount(), defaults.weakestStrength(), defaults.strongestStrength(),
                seasons, defaults.baseSeed(), defaults.individualVariation(), defaults.possessionTolerance(),
                defaults.coachTacticalReading());
    }

    public record EngineArguments(EngineChoice engine, List<String> others) {

        private static final String ENGINE_OPTION = "--engine=";

        public EngineArguments {
            Objects.requireNonNull(engine, "engine must not be null");
            others = List.copyOf(others);
        }

        public static EngineArguments parse(String[] arguments) {
            Objects.requireNonNull(arguments, "arguments must not be null");
            EngineChoice engine = EngineChoice.CURRENT;
            List<String> others = new ArrayList<>();
            for (String argument : arguments) {
                if (argument.startsWith(ENGINE_OPTION)) {
                    String value = valueOf(argument, ENGINE_OPTION);
                    engine = EngineChoice.fromOption(value);
                } else {
                    others.add(argument);
                }
            }
            return new EngineArguments(engine, others);
        }

        public List<String> positionals() {
            others.forEach(CalibrationBench::requirePositional);
            return others;
        }
    }

    private record Options(Path directory, EngineChoice engine, int seasons, int threads) {

        private static Options parse(String[] arguments) {
            EngineArguments engineArguments = EngineArguments.parse(arguments);
            BenchConfig defaults = BenchConfig.defaults();
            int seasons = defaults.seasons();
            int threads = DEFAULT_THREADS;
            List<String> directories = new ArrayList<>();
            for (String argument : engineArguments.others()) {
                if (argument.startsWith(SEASONS_OPTION)) {
                    seasons = wholeNumberOf(argument, SEASONS_OPTION);
                } else if (argument.startsWith(THREADS_OPTION)) {
                    threads = wholeNumberOf(argument, THREADS_OPTION);
                } else {
                    requirePositional(argument);
                    directories.add(argument);
                }
            }
            String directoryName = directories.isEmpty() ? DEFAULT_DIRECTORY : directories.get(0);
            Path directory = Path.of(directoryName);
            return new Options(directory, engineArguments.engine(), seasons, threads);
        }
    }

    private static void requirePositional(String argument) {
        if (argument.startsWith(OPTION_PREFIX)) {
            throw new IllegalArgumentException("unknown option '" + argument + "'");
        }
    }

    private static int wholeNumberOf(String argument, String option) {
        String value = valueOf(argument, option);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("option '" + argument + "' needs a whole number", exception);
        }
    }

    private static String valueOf(String argument, String option) {
        int valueStart = option.length();
        return argument.substring(valueStart);
    }
}
