package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;

public record FieldSetup(Deployment deployment, PlayStyle style) {

    public FieldSetup {
        Objects.requireNonNull(deployment, "deployment must not be null");
        Objects.requireNonNull(style, "style must not be null");
    }
}
