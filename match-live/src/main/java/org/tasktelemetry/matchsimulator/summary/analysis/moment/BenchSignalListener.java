package org.tasktelemetry.matchsimulator.summary.analysis.moment;

public interface BenchSignalListener {

    void signalRaised(BenchSignal signal);

    void signalCleared();
}
