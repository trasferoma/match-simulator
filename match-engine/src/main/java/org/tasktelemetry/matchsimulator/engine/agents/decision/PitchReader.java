package org.tasktelemetry.matchsimulator.engine.agents.decision;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.DecisionConfig;

public final class PitchReader {

    private final PitchGeometry geometry;
    private final DecisionConfig config;

    public PitchReader(PitchGeometry geometry, DecisionConfig config) {
        this.geometry = geometry;
        this.config = config;
    }

    public double valueOf(MatchSide side, double x, double y) {
        DecisionConfig.Value value = config.value();
        double depthShare = geometry.depthOf(side, x) / geometry.length();
        double advance = PitchGeometry.clamp(depthShare, 0, 1);
        double squared = advance * advance;
        double sixth = squared * squared * squared;
        double threat = value.buildUp() * squared + value.nearGoal() * sixth;
        double centreY = geometry.centreY();
        double offCentre = Math.abs(y - centreY) / centreY;
        return threat * (1 - value.widePenalty() * offCentre * advance);
    }

    public double spaceAt(PitchAgents agents, MatchSide side, double x, double y) {
        double nearest = geometry.length() * geometry.length();
        MatchSide opponents = side.opposite();
        for (PitchAgents.Agent agent : agents.onSide(opponents)) {
            double squared = PitchGeometry.squaredDistance(agent.x(), agent.y(), x, y);
            nearest = Math.min(nearest, squared);
        }
        return Math.sqrt(nearest);
    }

    public boolean isPressed(PitchAgents agents, PitchAgents.Agent agent, double radius) {
        return spaceAt(agents, agent.side(), agent.x(), agent.y()) < radius;
    }

    public double laneMargin(PitchAgents agents, PitchAgents.Agent passer, double toX, double toY) {
        DecisionConfig.Passing passing = config.passing();
        double length = PitchGeometry.distance(passer.x(), passer.y(), toX, toY);
        double margin = passing.widestMargin();
        MatchSide opponents = passer.side().opposite();
        for (PitchAgents.Agent agent : agents.onSide(opponents)) {
            double along = PitchGeometry.shareAlong(agent.x(), agent.y(), passer.x(), passer.y(), toX, toY);
            if (along > passing.laneStart()) {
                double gap = gapFrom(agent, passer.x(), passer.y(), toX, toY, along);
                double reach = passing.laneReach() + along * length * passing.laneReachGrowth();
                margin = Math.min(margin, gap - reach);
            }
        }
        return margin;
    }

    public int bodiesBetween(PitchAgents agents, PitchAgents.Agent shooter, double goalX, double reach) {
        double goalY = geometry.centreY();
        int bodies = 0;
        MatchSide opponents = shooter.side().opposite();
        for (PitchAgents.Agent agent : agents.onSide(opponents)) {
            if (agent.isGoalkeeper()) {
                continue;
            }
            double along = PitchGeometry.shareAlong(agent.x(), agent.y(), shooter.x(), shooter.y(), goalX, goalY);
            if (along > 0 && gapFrom(agent, shooter.x(), shooter.y(), goalX, goalY, along) < reach) {
                bodies++;
            }
        }
        return bodies;
    }

    private double gapFrom(PitchAgents.Agent agent, double fromX, double fromY, double toX, double toY,
            double along) {
        double pointX = fromX + (toX - fromX) * along;
        double pointY = fromY + (toY - fromY) * along;
        return PitchGeometry.distance(agent.x(), agent.y(), pointX, pointY);
    }
}
