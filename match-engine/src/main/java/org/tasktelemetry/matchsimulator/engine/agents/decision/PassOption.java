package org.tasktelemetry.matchsimulator.engine.agents.decision;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;

public record PassOption(PitchAgents.Agent receiver, double x, double y, boolean high, boolean cross,
        double value) {

    public PassOption {
        Objects.requireNonNull(receiver, "pass receiver must not be null");
    }
}
