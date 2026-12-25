package org.tasktelemetry.matchsimulator.engine.motion;

import java.util.Objects;
import java.util.Optional;

public record BallSpot(double x, double y, double height, Optional<PlayerSpot> carrier) {

    public BallSpot {
        Objects.requireNonNull(carrier, "ball carrier must not be null");
        if (height < 0) {
            throw new IllegalArgumentException("ball height must not be negative, was " + height);
        }
    }
}
