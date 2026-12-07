package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

public final class LeagueTimingBench {

    public static final long DEFAULT_SEED = 20261208L;
    public static final int WARM_UP_ROUNDS = 6;
    public static final int REPETITIONS = 3;

    private static final double NANOS_PER_MILLI = 1_000_000.0;
    private static final long BYTES_PER_MEGABYTE = 1024L * 1024L;
    private static final String PROCESSOR_VARIABLE = "PROCESSOR_IDENTIFIER";
    private static final String UNKNOWN_PROCESSOR = "non disponibile";
    private static final String MACHINE = "Processore: %s%nCore logici: %d, heap massimo JVM: %d MB%n"
            + "JDK: %s (%s), sistema: %s%n"
            + "Riscaldamento: %d giornate; misure ripetute: %d; la simulazione e' a un solo thread%n";
    private static final String LINE = "%-34s partite: %5d  totale: %9.0f ms  per partita: %6.2f ms%n";

    private final LeagueFactory factory;
    private final LeagueSimulator simulator;

    public LeagueTimingBench(LeagueFactory factory, LeagueSimulator simulator) {
        this.factory = Objects.requireNonNull(factory, "factory must not be null");
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
    }

    public static LeagueTimingBench standard() {
        LeagueFactory factory = LeagueFactory.standard();
        LeagueSimulator simulator = LeagueSimulator.standard();
        return new LeagueTimingBench(factory, simulator);
    }

    public static void main(String[] arguments) {
        long seed = arguments.length > 0 ? Long.parseLong(arguments[0]) : DEFAULT_SEED;
        LeagueTimingBench bench = standard();
        String report = bench.run(seed);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        output.print(report);
    }

    public String run(long seed) {
        League league = factory.generated(seed);
        warmUp(league);
        StringBuilder report = new StringBuilder();
        String machine = machineDescription();
        report.append(machine);
        for (int repetition = 1; repetition <= REPETITIONS; repetition++) {
            String heading = String.format("Misura %d di %d%n", repetition, REPETITIONS);
            String division = measureDivision(league);
            String round = measureRound(league);
            String season = measureSeason(league);
            report.append(heading).append(division).append(round).append(season);
        }
        return report.toString();
    }

    private void warmUp(League league) {
        Season season = new Season(league);
        for (int round = 1; round <= WARM_UP_ROUNDS; round++) {
            simulator.simulateRound(season);
        }
    }

    private String measureDivision(League league) {
        LeagueGroup group = league.groups().get(0);
        int matchCount = 0;
        long startedAt = System.nanoTime();
        for (int round = 1; round <= group.calendar().roundCount(); round++) {
            List<Fixture> fixtures = group.calendar().fixturesOf(round);
            for (Fixture fixture : fixtures) {
                simulator.simulateFixture(league, round, fixture);
                matchCount++;
            }
        }
        long elapsed = System.nanoTime() - startedAt;
        String label = "Una serie (" + group.groupId() + ")";
        return formatLine(label, matchCount, elapsed);
    }

    private String measureRound(League league) {
        Season season = new Season(league);
        long startedAt = System.nanoTime();
        simulator.simulateRound(season);
        long elapsed = System.nanoTime() - startedAt;
        List<LeagueGroup> groups = league.groups();
        int matchCount = groups.size() * groups.get(0).teams().size() / 2;
        return formatLine("Una giornata di tutte le serie", matchCount, elapsed);
    }

    private String measureSeason(League league) {
        Season season = new Season(league);
        long startedAt = System.nanoTime();
        simulator.simulateSeason(season);
        long elapsed = System.nanoTime() - startedAt;
        int matchCount = season.closedResults().stream()
                .mapToInt(List::size)
                .sum();
        return formatLine("Tutta la stagione", matchCount, elapsed);
    }

    private String formatLine(String label, int matchCount, long elapsedNanos) {
        double totalMillis = elapsedNanos / NANOS_PER_MILLI;
        double perMatchMillis = totalMillis / matchCount;
        return String.format(LINE, label, matchCount, totalMillis, perMatchMillis);
    }

    private String machineDescription() {
        Runtime runtime = Runtime.getRuntime();
        String processor = System.getenv().getOrDefault(PROCESSOR_VARIABLE, UNKNOWN_PROCESSOR);
        long maximumHeapMegabytes = runtime.maxMemory() / BYTES_PER_MEGABYTE;
        String javaVersion = System.getProperty("java.version");
        String javaVendor = System.getProperty("java.vendor");
        String operatingSystem = System.getProperty("os.name");
        int logicalCores = runtime.availableProcessors();
        return String.format(MACHINE, processor, logicalCores, maximumHeapMegabytes, javaVersion, javaVendor,
                operatingSystem, WARM_UP_ROUNDS, REPETITIONS);
    }
}
