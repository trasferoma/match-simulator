package org.tasktelemetry.matchsimulator.calibration.analysis;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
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
import org.tasktelemetry.matchsimulator.summary.report.MatchAnalysisPresenter;

public final class AnalysisBench {

    private static final String MATRIX_MODE = "matrix";
    private static final String DISTRIBUTIONS_MODE = "distributions";
    private static final String SAMPLES_MODE = "samples";
    private static final int SAMPLES_SEASONS = 3;
    private static final Set<String> KNOWN_MODES = Set.of(MATRIX_MODE, DISTRIBUTIONS_MODE, SAMPLES_MODE);
    private static final String USAGE = "usage: AnalysisBench " + MATRIX_MODE + "|" + DISTRIBUTIONS_MODE + "|"
            + SAMPLES_MODE + " [samples (matrix), seasons (distributions) or matches (samples)] [seed]";

    private final AnalysisLeagueSimulation leagueSimulation;
    private final StyleMatrixSimulation matrixSimulation;
    private final AnalysisReport report;
    private final AnalysisSampleSelector sampleSelector;
    private final AnalysisSamplePrinter samplePrinter;

    AnalysisBench(AnalysisLeagueSimulation leagueSimulation, StyleMatrixSimulation matrixSimulation,
            AnalysisReport report, AnalysisSampleSelector sampleSelector, AnalysisSamplePrinter samplePrinter) {
        this.leagueSimulation = Objects.requireNonNull(leagueSimulation, "league simulation must not be null");
        this.matrixSimulation = Objects.requireNonNull(matrixSimulation, "matrix simulation must not be null");
        this.report = Objects.requireNonNull(report, "report must not be null");
        this.sampleSelector = Objects.requireNonNull(sampleSelector, "sample selector must not be null");
        this.samplePrinter = Objects.requireNonNull(samplePrinter, "sample printer must not be null");
    }

    public static AnalysisBench standard(AnalysisBenchConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        BenchConfig benchConfig = BenchConfig.defaults();
        RoleProfiles profiles = RoleProfiles.defaults();
        LeagueGenerator generator = new LeagueGenerator(benchConfig, profiles);
        MatchPreparation preparation = MatchPreparation.standard();
        EngineConfig engineConfig = EngineConfig.defaults();
        MatchEngine engine = new MatchEngine(engineConfig);
        LiveMatch liveMatch = new LiveMatch(engine);
        AnalysisConfig analysisConfig = AnalysisConfig.defaults();
        AnalysedMatchReader matchReader = new AnalysedMatchReader(analysisConfig);
        AnalysisLeagueSimulation leagueSimulation = new AnalysisLeagueSimulation(config, generator, preparation,
                liveMatch, matchReader);
        StyleMatrixSimulation matrixSimulation = new StyleMatrixSimulation(config, generator, preparation,
                liveMatch);
        AnalysisReport report = new AnalysisReport(config);
        AnalysisSampleSelector sampleSelector = new AnalysisSampleSelector(config);
        MatchAnalysisPresenter presenter = MatchAnalysisPresenter.italian();
        AnalysisSamplePrinter samplePrinter = new AnalysisSamplePrinter(config, presenter);
        return new AnalysisBench(leagueSimulation, matrixSimulation, report, sampleSelector, samplePrinter);
    }

    public static void main(String[] arguments) {
        requireKnownMode(arguments);
        String mode = arguments[0];
        AnalysisBenchConfig config = readConfig(mode, arguments);
        AnalysisBench bench = standard(config);
        String text = bench.run(mode);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        output.print(text);
    }

    private String run(String mode) {
        return switch (mode) {
            case MATRIX_MODE -> measureStyleMatrix();
            case SAMPLES_MODE -> printSamples();
            default -> measureDistributions();
        };
    }

    public String measureStyleMatrix() {
        StyleMatrixMeasurement measurement = matrixSimulation.simulate();
        return report.renderStyleMatrix(measurement);
    }

    public String measureDistributions() {
        List<AnalysedMatch> matches = leagueSimulation.simulate();
        AnalysisStatistics statistics = new AnalysisStatistics(matches);
        return report.renderDistributions(statistics);
    }

    public String printSamples() {
        List<AnalysedMatch> matches = leagueSimulation.simulate();
        List<AnalysisSample> samples = sampleSelector.select(matches);
        return samplePrinter.render(samples);
    }

    private static void requireKnownMode(String[] arguments) {
        boolean hasKnownMode = arguments.length > 0 && KNOWN_MODES.contains(arguments[0]);
        if (!hasKnownMode) {
            throw new IllegalArgumentException(USAGE);
        }
    }

    private static AnalysisBenchConfig readConfig(String mode, String[] arguments) {
        AnalysisBenchConfig defaults = AnalysisBenchConfig.defaults();
        long baseSeed = arguments.length > 2 ? Long.parseLong(arguments[2]) : defaults.baseSeed();
        AnalysisBenchConfig seeded = defaults.withBaseSeed(baseSeed);
        if (SAMPLES_MODE.equals(mode)) {
            return readSamplesConfig(seeded, arguments);
        }
        if (arguments.length < 2) {
            return seeded;
        }
        int count = Integer.parseInt(arguments[1]);
        if (MATRIX_MODE.equals(mode)) {
            return seeded.withMatrixSamples(count);
        }
        return seeded.withSeasons(count);
    }

    private static AnalysisBenchConfig readSamplesConfig(AnalysisBenchConfig seeded, String[] arguments) {
        AnalysisBenchConfig shortLeague = seeded.withSeasons(SAMPLES_SEASONS);
        if (arguments.length < 2) {
            return shortLeague;
        }
        int matches = Integer.parseInt(arguments[1]);
        return shortLeague.withSampleCount(matches);
    }
}
