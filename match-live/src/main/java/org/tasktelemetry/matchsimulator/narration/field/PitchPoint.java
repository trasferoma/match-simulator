package org.tasktelemetry.matchsimulator.narration.field;

public record PitchPoint(double x, double y) {

    public PitchPoint {
        requireWithinPitch("x", x);
        requireWithinPitch("y", y);
    }

    private static void requireWithinPitch(String coordinate, double value) {
        boolean withinPitch = value >= 0.0 && value <= 1.0;
        if (!withinPitch) {
            throw new IllegalArgumentException(
                    "pitch coordinate " + coordinate + " must be finite and within [0, 1], was " + value);
        }
    }
}
