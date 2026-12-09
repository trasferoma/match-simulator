package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

public final class CupCostMeter {

    private static final double NANOS_PER_MILLI = 1_000_000.0;

    private final LeagueSimulator simulator;
    private final int warmUpRounds;
    private final int repetitions;

    public CupCostMeter(LeagueSimulator simulator, int warmUpRounds, int repetitions) {
        this.simulator = Objects.requireNonNull(simulator, "simulator must not be null");
        this.warmUpRounds = warmUpRounds;
        this.repetitions = repetitions;
    }

    public static CupCostMeter standard() {
        LeagueSimulator simulator = LeagueSimulator.standard();
        return new CupCostMeter(simulator, LeagueTimingBench.WARM_UP_ROUNDS, LeagueTimingBench.REPETITIONS);
    }

    public CupCostComparison measure(League league) {
        Objects.requireNonNull(league, "league must not be null");
        warmUp(league);
        long withoutCupNanos = 0;
        long withCupNanos = 0;
        for (int repetition = 1; repetition <= repetitions; repetition++) {
            Season seasonWithoutCup = new Season(league);
            withoutCupNanos += timeSeason(seasonWithoutCup);
            Season seasonWithCup = Season.started(league);
            withCupNanos += timeSeason(seasonWithCup);
        }
        double withoutCupMillis = withoutCupNanos / NANOS_PER_MILLI / repetitions;
        double withCupMillis = withCupNanos / NANOS_PER_MILLI / repetitions;
        return new CupCostComparison(withoutCupMillis, withCupMillis, repetitions);
    }

    private void warmUp(League league) {
        int seasonRounds = league.groups().get(0).calendar().roundCount();
        int rounds = Math.min(warmUpRounds, seasonRounds);
        Season seasonWithoutCup = new Season(league);
        Season seasonWithCup = Season.started(league);
        warmUpRounds(seasonWithoutCup, rounds);
        warmUpRounds(seasonWithCup, rounds);
    }

    private void warmUpRounds(Season season, int rounds) {
        for (int round = 1; round <= rounds; round++) {
            simulator.simulateRound(season);
        }
    }

    private long timeSeason(Season season) {
        long startedAt = System.nanoTime();
        simulator.simulateSeason(season);
        return System.nanoTime() - startedAt;
    }
}
