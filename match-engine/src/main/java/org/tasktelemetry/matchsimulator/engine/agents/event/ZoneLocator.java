package org.tasktelemetry.matchsimulator.engine.agents.event;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.BallConfig;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;

public final class ZoneLocator {

    private static final ZoneRole[] ROLES = ZoneRole.values();

    private final PitchGeometry geometry;
    private final BallConfig.Recording config;

    public ZoneLocator(PitchGeometry geometry, BallConfig.Recording config) {
        this.geometry = geometry;
        this.config = config;
    }

    public ZoneRole roleOf(double x, double y, MatchSide side) {
        double depth = geometry.depthOf(side, x);
        if (isInsideArea(depth, y)) {
            return ZoneRole.OWN_BOX;
        }
        if (isInsideArea(geometry.length() - depth, y)) {
            return ZoneRole.OPPONENT_BOX;
        }
        double bandLength = geometry.length() / ROLES.length;
        int band = (int) PitchGeometry.clamp(depth / bandLength, 1, ROLES.length - 2);
        return ROLES[band];
    }

    public boolean isInsideArea(double depthFromGoalLine, double y) {
        double centreY = geometry.centreY();
        double offCentre = Math.abs(y - centreY);
        return depthFromGoalLine <= config.areaDepth() && offCentre <= config.areaHalfWidth();
    }
}
