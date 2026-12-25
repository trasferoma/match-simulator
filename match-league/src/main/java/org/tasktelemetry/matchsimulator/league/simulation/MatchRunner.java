package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;

public final class MatchRunner {

    private static final int ONE_AT_A_TIME = 1;
    private static final String INTERRUPTED = "the matches were interrupted";

    private final int threadCount;

    private MatchRunner(int threadCount) {
        this.threadCount = threadCount;
    }

    public static MatchRunner inSequence() {
        return new MatchRunner(ONE_AT_A_TIME);
    }

    public static MatchRunner onThreads(int threadCount) {
        if (threadCount < ONE_AT_A_TIME) {
            throw new IllegalArgumentException("the thread count must be positive, was " + threadCount);
        }
        return new MatchRunner(threadCount);
    }

    public static MatchRunner onSpareProcessors() {
        Runtime runtime = Runtime.getRuntime();
        int processorCount = runtime.availableProcessors();
        int spareCount = Math.max(ONE_AT_A_TIME, processorCount - 1);
        return new MatchRunner(spareCount);
    }

    <T> List<T> play(List<Supplier<T>> matches) {
        if (threadCount == ONE_AT_A_TIME) {
            return matches.stream()
                    .map(Supplier::get)
                    .toList();
        }
        return playInParallel(matches);
    }

    private <T> List<T> playInParallel(List<Supplier<T>> matches) {
        List<Callable<T>> tasks = matches.stream()
                .map(this::taskOf)
                .toList();
        ExecutorService workers = Executors.newFixedThreadPool(threadCount);
        try {
            List<Future<T>> played = workers.invokeAll(tasks);
            return played.stream()
                    .map(this::resultOf)
                    .toList();
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(INTERRUPTED, interruption);
        } finally {
            workers.shutdown();
        }
    }

    private <T> Callable<T> taskOf(Supplier<T> match) {
        return match::get;
    }

    private <T> T resultOf(Future<T> played) {
        try {
            return played.get();
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(INTERRUPTED, interruption);
        } catch (ExecutionException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof Error error) {
                throw error;
            }
            throw (RuntimeException) cause;
        }
    }
}
