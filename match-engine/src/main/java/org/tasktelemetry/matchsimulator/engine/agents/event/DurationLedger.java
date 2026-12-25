package org.tasktelemetry.matchsimulator.engine.agents.event;

public final class DurationLedger {

    private final int stepsPerSecond;
    private int pendingSteps;

    public DurationLedger(double stepSeconds) {
        if (stepSeconds <= 0 || stepSeconds > 1) {
            throw new IllegalArgumentException("step seconds must be above 0 and at most 1, was " + stepSeconds);
        }
        this.stepsPerSecond = (int) Math.round(1 / stepSeconds);
    }

    public void tick() {
        pendingSteps++;
    }

    public int pendingSeconds() {
        return pendingSteps / stepsPerSecond;
    }

    public int takeWholeSeconds() {
        int seconds = pendingSeconds();
        pendingSteps -= seconds * stepsPerSecond;
        return seconds;
    }

    public void reset() {
        pendingSteps = 0;
    }
}
