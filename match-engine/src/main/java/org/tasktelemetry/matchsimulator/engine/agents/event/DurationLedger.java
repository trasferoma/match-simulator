package org.tasktelemetry.matchsimulator.engine.agents.event;

public final class DurationLedger {

    private final int stepsPerSecond;
    private final int clockPace;
    private int pendingClockSteps;

    public DurationLedger(double stepSeconds, int clockPace) {
        if (stepSeconds <= 0 || stepSeconds > 1) {
            throw new IllegalArgumentException("step seconds must be above 0 and at most 1, was " + stepSeconds);
        }
        this.stepsPerSecond = (int) Math.round(1 / stepSeconds);
        this.clockPace = clockPace;
    }

    public void tick() {
        pendingClockSteps += clockPace;
    }

    public int pendingSeconds() {
        return pendingClockSteps / stepsPerSecond;
    }

    public int pendingPlayedSeconds() {
        return pendingClockSteps / (stepsPerSecond * clockPace);
    }

    public int takeWholeSeconds() {
        int seconds = pendingSeconds();
        pendingClockSteps -= seconds * stepsPerSecond;
        return seconds;
    }

    public void reset() {
        pendingClockSteps = 0;
    }
}
