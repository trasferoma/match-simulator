package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;

public final class StandingsCurveSimulator {

    private final LeagueFactory factory;
    private final LeagueSimulator simulator;
    private final StandingsCalculator calculator;

    public StandingsCurveSimulator(
            LeagueFactory factory, LeagueSimulator simulator, StandingsCalculator calculator) {
        this.factory = Objects.requireNonNull(factory, "league factory must not be null");
        this.simulator = Objects.requireNonNull(simulator, "league simulator must not be null");
        this.calculator = Objects.requireNonNull(calculator, "standings calculator must not be null");
    }

    public static StandingsCurveSimulator standard() {
        LeagueFactory factory = LeagueFactory.standard();
        LeagueSimulator simulator = LeagueSimulator.standard();
        StandingsCalculator calculator = new StandingsCalculator();
        return new StandingsCurveSimulator(factory, simulator, calculator);
    }

    public SimulatedCurves simulate(long baseSeed, int seasonCount) {
        if (seasonCount < 1) {
            throw new IllegalArgumentException("at least one season must be simulated, was " + seasonCount);
        }
        List<SimulatedSeason> seasons = IntStream.range(0, seasonCount)
                .mapToObj(index -> simulateSeason(baseSeed, index))
                .toList();
        return new SimulatedCurves(seasons);
    }

    private SimulatedSeason simulateSeason(long baseSeed, int index) {
        long leagueSeed = SeedMixer.mix(baseSeed, index);
        League generated = factory.generated(leagueSeed);
        LeagueGroup firstDivisionGroup = generated.groups().get(0);
        List<LeagueGroup> firstDivisionGroups = List.of(firstDivisionGroup);
        League firstDivisionOnly = new League(leagueSeed, firstDivisionGroups, null);
        Season season = new Season(firstDivisionOnly);
        simulator.simulateSeason(season);
        Standings standings = calculator.calculate(season, firstDivisionGroup);
        List<Integer> points = standings.rows().stream()
                .map(StandingsRow::points)
                .toList();
        return new SimulatedSeason(leagueSeed, points);
    }

    public record SimulatedSeason(long leagueSeed, List<Integer> pointsByPosition) {

        public SimulatedSeason {
            Objects.requireNonNull(pointsByPosition, "points by position must not be null");
            pointsByPosition = List.copyOf(pointsByPosition);
        }
    }

    public record SimulatedCurves(List<SimulatedSeason> seasons) {

        public SimulatedCurves {
            Objects.requireNonNull(seasons, "simulated seasons must not be null");
            seasons = List.copyOf(seasons);
        }

        public List<Long> leagueSeeds() {
            return seasons.stream()
                    .map(SimulatedSeason::leagueSeed)
                    .toList();
        }

        public List<Double> averagePoints() {
            int positionCount = seasons.get(0).pointsByPosition().size();
            return IntStream.range(0, positionCount)
                    .mapToObj(this::averageAtPosition)
                    .toList();
        }

        private double averageAtPosition(int index) {
            return seasons.stream()
                    .mapToInt(season -> season.pointsByPosition().get(index))
                    .average()
                    .orElseThrow();
        }
    }
}
