package org.tasktelemetry.matchsimulator.summary.analysis;

import java.util.Objects;

public record Figure(FigureName name, double value) {

    public Figure {
        Objects.requireNonNull(name, "figure name must not be null");
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("figure value must be finite, was " + value);
        }
    }
}
