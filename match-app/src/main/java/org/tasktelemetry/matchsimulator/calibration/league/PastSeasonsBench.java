package org.tasktelemetry.matchsimulator.calibration.league;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.management.SquadStrengthMeter;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.past.PastProgress;
import org.tasktelemetry.matchsimulator.league.past.PastSeasonsSimulator;
import org.tasktelemetry.matchsimulator.league.simulation.MatchRunner;

public final class PastSeasonsBench {

    private static final double NANOS_PER_SECOND = 1_000_000_000.0;
    private static final String HEADING = "Seme %d, tempo delle stagioni passate: %.1f s%n";
    private static final String LINE = "Serie %s: forza media alla Stagione 1 %.2f, alla Stagione %d %.2f%n";

    private final LeagueFactory factory;
    private final PastSeasonsSimulator past;
    private final SquadStrengthMeter meter;

    public PastSeasonsBench(LeagueFactory factory, PastSeasonsSimulator past, SquadStrengthMeter meter) {
        this.factory = Objects.requireNonNull(factory, "factory must not be null");
        this.past = Objects.requireNonNull(past, "past seasons simulator must not be null");
        this.meter = Objects.requireNonNull(meter, "squad strength meter must not be null");
    }

    public static PastSeasonsBench standard() {
        LeagueFactory factory = LeagueFactory.standard();
        MatchRunner runner = MatchRunner.onSpareProcessors();
        PastSeasonsSimulator past = PastSeasonsSimulator.standard(runner);
        SquadStrengthMeter meter = new SquadStrengthMeter();
        return new PastSeasonsBench(factory, past, meter);
    }

    public static void main(String[] arguments) {
        List<Long> seeds = seedsOf(arguments);
        PastSeasonsBench bench = standard();
        String report = bench.run(seeds);
        PrintStream output = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        output.print(report);
    }

    public String run(List<Long> seeds) {
        Objects.requireNonNull(seeds, "seeds must not be null");
        return seeds.stream()
                .map(this::measurementOf)
                .collect(Collectors.joining());
    }

    private static List<Long> seedsOf(String[] arguments) {
        if (arguments.length == 0) {
            return List.of(LeagueFactory.BUNDLED_SEED);
        }
        return Arrays.stream(arguments)
                .map(Long::parseLong)
                .toList();
    }

    private String measurementOf(long seed) {
        League league = factory.generated(seed);
        long startedAt = System.nanoTime();
        Season reached = past.play(league, this::ignoreProgress);
        long finishedAt = System.nanoTime();
        double elapsedSeconds = (finishedAt - startedAt) / NANOS_PER_SECOND;
        String heading = String.format(HEADING, seed, elapsedSeconds);
        String comparison = comparisonOf(league, reached);
        return heading + comparison;
    }

    private void ignoreProgress(PastProgress progress) {
    }

    private String comparisonOf(League initial, Season reached) {
        Map<String, Double> atStart = strengthByDivisionOf(initial);
        Map<String, Double> afterThePast = strengthByDivisionOf(reached.league());
        int reachedSeason = reached.seasonNumber();
        return linesComparing(atStart, reachedSeason, afterThePast);
    }

    private String linesComparing(Map<String, Double> atStart, int reachedSeason,
            Map<String, Double> afterThePast) {
        return atStart.entrySet().stream()
                .map(division -> lineOf(division.getKey(), division.getValue(), reachedSeason, afterThePast))
                .collect(Collectors.joining());
    }

    private String lineOf(String division, double atStart, int reachedSeason, Map<String, Double> afterThePast) {
        double reachedStrength = afterThePast.get(division);
        return String.format(LINE, division, atStart, reachedSeason, reachedStrength);
    }

    private Map<String, Double> strengthByDivisionOf(League league) {
        Collector<Map.Entry<String, Double>, ?, Double> averageStrength =
                Collectors.averagingDouble(Map.Entry::getValue);
        return league.groups().stream()
                .flatMap(this::teamStrengthsOf)
                .collect(Collectors.groupingBy(Map.Entry::getKey, LinkedHashMap::new, averageStrength));
    }

    private Stream<Map.Entry<String, Double>> teamStrengthsOf(LeagueGroup group) {
        String division = group.division();
        return group.teams().stream()
                .map(team -> teamStrengthOf(division, team));
    }

    private Map.Entry<String, Double> teamStrengthOf(String division, LeagueTeam team) {
        double strength = meter.strengthOf(team.squad());
        return Map.entry(division, strength);
    }
}
