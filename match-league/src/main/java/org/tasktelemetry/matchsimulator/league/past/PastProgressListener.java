package org.tasktelemetry.matchsimulator.league.past;

@FunctionalInterface
public interface PastProgressListener {

    void advanced(PastProgress progress);
}
