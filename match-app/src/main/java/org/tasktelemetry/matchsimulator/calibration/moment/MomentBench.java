package org.tasktelemetry.matchsimulator.calibration.moment;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.tasktelemetry.matchsimulator.calibration.BenchConfig;
import org.tasktelemetry.matchsimulator.calibration.LeagueGenerator;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.BenchSignal;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReadingConfig;
import org.tasktelemetry.matchsimulator.summary.report.MomentReadingPresenter;

public final class MomentBench {

    private static final String DISTRIBUTIONS_MODE = "distributions";
    private static final String SIGNALS_MODE = "signals";
    private static final String SAMPLES_MODE = "samples";
    private static final int SAMPLES_SEASONS = 1;
    private static final Set<String> KNOWN_MODES = Set.of(DISTRIBUTIONS_MODE, SIGNALS_MODE, SAMPLES_MODE);
    private static final String USAGE = "usage: MomentBench " + DISTRIBUTIONS_MODE + "|" + SIGNALS_MODE + "|"
            + SAMPLES_MODE + " [seasons (distributions, signals) or matches (samples)] [seed]"
            + " [notice percentile] [critical percentile]";

    private final MomentBenchConfig config;
    private final AnalysisConfig analysis;
    private final MomentLeagueSimulation simulation;
    private final SignalReplayer replayer;
    private final MomentReport report;
    private final MomentSamplePrinter samplePrinter;

    MomentBench(MomentBenchConfig config, AnalysisConfig analysis, MomentLeagueSimulation simulation,
            SignalReplayer replayer, MomentReport report, MomentSamplePrinter samplePrinter) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.analysis = Objects.requireNonNull(analysis, "analysis config must not be null");
        this.simulation = Objects.requireNonNull(simulation, "simulation must not be null");
        this.replayer = Objects.requireNonNull(replayer, "replayer must not be null");
        this.report = Objects.requireNonNull(report, "report must not be null");
        this.samplePrinter = Objects.requireNonNull(samplePrinter, "sample printer must not be null");
    }

    public static MomentBench standard(MomentBenchConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        BenchConfig benchConfig = BenchConfig.defaults();
        RoleProfiles profiles = RoleProfiles.defaults();
        LeagueGenerator generator = new LeagueGenerator(benchConfig, profiles);
        MatchPreparation preparation = MatchPreparation.standard();
        EngineConfig engineConfig = EngineConfig.defaults();
        MatchEngine engine = new MatchEngine(engineConfig);
        LiveMatch liveMatch = new LiveMatch(engine);
        AnalysisConfig analysisConfig = AnalysisConfig.defaults();
        MomentReadingConfig readingConfig = config.readingConfig();
        MomentLeagueSimulation simulation = new MomentLeagueSimulation(config, generator, preparation, liveMatch);
        SignalReplayer replayer = new SignalReplayer(analysisConfig, readingConfig);
        MomentReport report = new MomentReport(config);
        MomentReadingPresenter presenter = MomentReadingPresenter.italian();
        MomentSamplePrinter samplePrinter = new MomentSamplePrinter(config, analysisConfig, replayer, presenter);
        return new MomentBench(config, analysisConfig, simulation, replayer, report, samplePrinter);
    }

    public static void main(String[] arguments) {
        requireKnownMode(arguments);
        String mode = arguments[0];
        MomentBenchConfig config = readConfig(mode, arguments);
        MomentBench bench = standard(config);
        String text = bench.run(mode);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        output.print(text);
    }

    public String measureDistributions() {
        MomentDistributionMeasurer measurer = new MomentDistributionMeasurer(config, analysis);
        simulation.play(measurer::observe);
        return report.renderDistributions(measurer);
    }

    public String measureSignals() {
        List<List<BenchSignal>> signalsPerTeamMatch = new ArrayList<>();
        simulation.play(match -> collectSignalsOf(match, signalsPerTeamMatch));
        SignalFrequencyMeasurer measurer = new SignalFrequencyMeasurer(signalsPerTeamMatch);
        return report.renderSignals(measurer);
    }

    public String printSamples() {
        MomentSampleSelector selector = new MomentSampleSelector(config, analysis, replayer);
        simulation.play(selector::consider);
        List<MomentSample> samples = selector.samples();
        return samplePrinter.render(samples);
    }

    private void collectSignalsOf(PlayedMatchEvents match, List<List<BenchSignal>> collected) {
        List<List<BenchSignal>> signalsOfBothSides = replayer.replay(match);
        collected.addAll(signalsOfBothSides);
    }

    private String run(String mode) {
        return switch (mode) {
            case SIGNALS_MODE -> measureSignals();
            case SAMPLES_MODE -> printSamples();
            default -> measureDistributions();
        };
    }

    private static void requireKnownMode(String[] arguments) {
        boolean hasKnownMode = arguments.length > 0 && KNOWN_MODES.contains(arguments[0]);
        if (!hasKnownMode) {
            throw new IllegalArgumentException(USAGE);
        }
    }

    private static MomentBenchConfig readConfig(String mode, String[] arguments) {
        MomentBenchConfig defaults = MomentBenchConfig.defaults();
        long baseSeed = arguments.length > 2 ? Long.parseLong(arguments[2]) : defaults.baseSeed();
        MomentBenchConfig seeded = defaults.withBaseSeed(baseSeed);
        MomentBenchConfig withPercentiles = readPercentiles(seeded, arguments);
        if (SAMPLES_MODE.equals(mode)) {
            return readSamplesConfig(withPercentiles, arguments);
        }
        if (arguments.length < 2) {
            return withPercentiles;
        }
        int seasons = Integer.parseInt(arguments[1]);
        return withPercentiles.withSeasons(seasons);
    }

    private static MomentBenchConfig readPercentiles(MomentBenchConfig seeded, String[] arguments) {
        if (arguments.length < 5) {
            return seeded;
        }
        double notice = Double.parseDouble(arguments[3]);
        double critical = Double.parseDouble(arguments[4]);
        return seeded.withPercentiles(notice, critical);
    }

    private static MomentBenchConfig readSamplesConfig(MomentBenchConfig seeded, String[] arguments) {
        MomentBenchConfig shortLeague = seeded.withSeasons(SAMPLES_SEASONS);
        if (arguments.length < 2) {
            return shortLeague;
        }
        int matches = Integer.parseInt(arguments[1]);
        return shortLeague.withSampleCount(matches);
    }
}
