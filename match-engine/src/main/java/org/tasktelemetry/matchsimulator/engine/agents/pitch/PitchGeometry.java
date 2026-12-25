package org.tasktelemetry.matchsimulator.engine.agents.pitch;

import org.tasktelemetry.matchsimulator.engine.MatchSide;

public record PitchGeometry(double length, double width) {

    public PitchGeometry {
        if (length <= 0 || width <= 0) {
            throw new IllegalArgumentException("pitch sides must be positive, were " + length + " and " + width);
        }
    }

    public static double squaredDistance(double fromX, double fromY, double toX, double toY) {
        double alongX = toX - fromX;
        double alongY = toY - fromY;
        return alongX * alongX + alongY * alongY;
    }

    public static double distance(double fromX, double fromY, double toX, double toY) {
        double squared = squaredDistance(fromX, fromY, toX, toY);
        return Math.sqrt(squared);
    }

    public static double shareAlong(double x, double y, double fromX, double fromY, double toX, double toY) {
        double alongX = toX - fromX;
        double alongY = toY - fromY;
        double squaredLength = alongX * alongX + alongY * alongY;
        if (squaredLength == 0) {
            return 0;
        }
        double projection = (x - fromX) * alongX + (y - fromY) * alongY;
        return clamp(projection / squaredLength, 0, 1);
    }

    public static double clamp(double value, double minimum, double maximum) {
        double capped = Math.min(value, maximum);
        return Math.max(minimum, capped);
    }

    public double centreX() {
        return length / 2;
    }

    public double centreY() {
        return width / 2;
    }

    public double depthOf(MatchSide side, double x) {
        return side == MatchSide.HOME ? x : length - x;
    }

    public double forward(MatchSide side, double metres) {
        return side == MatchSide.HOME ? metres : -metres;
    }

    public double xAtDepth(MatchSide side, double depth) {
        return depthOf(side, depth);
    }
}
