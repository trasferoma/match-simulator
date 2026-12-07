package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.league.StandingsCurveSimulator.SimulatedCurves;

public final class LeagueShapeBench {

    public static final long DEFAULT_BASE_SEED = 20261207L;
    public static final int DEFAULT_SEASON_COUNT = 8;

    private static final long NANOS_PER_MILLI = 1_000_000L;
    private static final String DEFAULT_DIRECTORY = "data/calibration";
    private static final double REPORT_TOLERANCE_POINTS = 3.0;
    private static final String SUMMARY = "Stagioni reali: %d, stagioni simulate: %d, seme base: %d%n"
            + "Posizioni oltre la forbice piu' %.0f punti: %s%n%n";

    private final RealStandingsCurveReader reader;
    private final StandingsCurveSimulator simulator;

    public LeagueShapeBench(RealStandingsCurveReader reader, StandingsCurveSimulator simulator) {
        this.reader = Objects.requireNonNull(reader, "reader must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
    }

    public static LeagueShapeBench standard() {
        RealStandingsCurveReader reader = new RealStandingsCurveReader();
        StandingsCurveSimulator simulator = StandingsCurveSimulator.standard();
        return new LeagueShapeBench(reader, simulator);
    }

    public static void main(String[] arguments) {
        String directoryName = arguments.length > 0 ? arguments[0] : DEFAULT_DIRECTORY;
        int seasonCount = arguments.length > 1 ? Integer.parseInt(arguments[1]) : DEFAULT_SEASON_COUNT;
        long baseSeed = arguments.length > 2 ? Long.parseLong(arguments[2]) : DEFAULT_BASE_SEED;
        LeagueShapeBench bench = standard();
        Path directory = Path.of(directoryName);
        String report = bench.run(directory, baseSeed, seasonCount);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        output.print(report);
    }

    public String run(Path directory, long baseSeed, int seasonCount) {
        RealStandingsCurve real = reader.read(directory);
        long startedAt = System.nanoTime();
        SimulatedCurves simulated = simulator.simulate(baseSeed, seasonCount);
        long finishedAt = System.nanoTime();
        long elapsedMillis = (finishedAt - startedAt) / NANOS_PER_MILLI;
        List<Double> averages = simulated.averagePoints();
        List<Integer> beyond = real.positionsBeyondTolerance(averages, REPORT_TOLERANCE_POINTS);
        String summary = String.format(SUMMARY, real.seasonCount(), seasonCount, baseSeed,
                REPORT_TOLERANCE_POINTS, beyond);
        String comparison = real.comparisonWith(averages);
        String timing = String.format("Tempo di simulazione: %d ms%n", elapsedMillis);
        return summary + comparison + timing;
    }
}
