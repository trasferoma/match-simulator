package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Objects;

public record DivisionStrength(String division, double strength) {

    public DivisionStrength {
        Objects.requireNonNull(division, "division must not be null");
    }
}
