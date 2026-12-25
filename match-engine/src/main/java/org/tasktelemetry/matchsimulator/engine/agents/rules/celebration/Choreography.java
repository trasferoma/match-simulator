package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

public interface Choreography {

    PitchPoint meetingPoint();

    Formation formationAt(int step, int mates);

    default double scorerPace() {
        return 1;
    }
}
