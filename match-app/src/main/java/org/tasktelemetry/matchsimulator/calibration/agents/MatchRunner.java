package org.tasktelemetry.matchsimulator.calibration.agents;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;

import org.tasktelemetry.matchsimulator.engine.PlayableMatch;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

final class MatchRunner {

    private final int threads;
    private final MatchSummaryCalculator summaryCalculator = new MatchSummaryCalculator();

    MatchRunner(int threads) {
        this.threads = threads;
    }

    int threads() {
        return threads;
    }

    <T, R> List<R> measureAll(List<T> items, Function<T, R> measure) {
        List<Callable<R>> tasks = items.stream()
                .map(item -> taskOf(item, measure))
                .toList();
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<R>> futures = pool.invokeAll(tasks);
            return futures.stream()
                    .map(MatchRunner::resultOf)
                    .toList();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("the measurement was interrupted", exception);
        }
    }

    List<MatchEvent> play(SimulationEngine engine, PreparedMatch prepared, long seed) {
        return play(engine, prepared.home(), prepared.away(), seed);
    }

    MatchSummary summaryOf(SimulationEngine engine, PreparedMatch prepared, long seed) {
        return summaryOf(engine, prepared.home(), prepared.away(), seed);
    }

    MatchSummary summaryOf(SimulationEngine engine, Team home, Team away, long seed) {
        List<MatchEvent> events = play(engine, home, away, seed);
        return summaryCalculator.summarize(events);
    }

    private List<MatchEvent> play(SimulationEngine engine, Team home, Team away, long seed) {
        PlayableMatch match = engine.start(home, away, seed);
        while (!match.isFinished()) {
            match.step();
        }
        return match.events();
    }

    private static <T, R> Callable<R> taskOf(T item, Function<T, R> measure) {
        return () -> measure.apply(item);
    }

    private static <R> R resultOf(Future<R> future) {
        try {
            return future.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("the measurement was interrupted", exception);
        } catch (ExecutionException exception) {
            throw new IllegalStateException("a measured match failed", exception.getCause());
        }
    }
}
