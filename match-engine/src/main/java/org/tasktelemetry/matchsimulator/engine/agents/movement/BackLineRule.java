package org.tasktelemetry.matchsimulator.engine.agents.movement;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlan;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.config.agents.BlockConfig;

public final class BackLineRule {

    private final PitchGeometry geometry;
    private final BlockConfig config;
    private final SidePlans plans;

    public BackLineRule(PitchGeometry geometry, BlockConfig config, SidePlans plans) {
        this.geometry = Objects.requireNonNull(geometry, "pitch geometry must not be null");
        this.config = Objects.requireNonNull(config, "block configuration must not be null");
        this.plans = Objects.requireNonNull(plans, "side plans must not be null");
    }

    public double lengthFor(double possessionShare) {
        BlockConfig.Size size = config.size();
        double blendedLength = blended(size.defendingLength(), size.attackingLength(), possessionShare);
        return Math.max(size.minimumLength(), blendedLength);
    }

    public double depthFor(MatchSide side, double ballDepth, double possessionShare) {
        BlockConfig.Line line = config.line();
        GamePlan.Height height = plans.planOf(side).height();
        double raise = blended(height.defendingShift(), height.attackingShift(), possessionShare);
        double push = blended(line.defendingPush(), line.attackingPush(), possessionShare) + raise;
        double centre = geometry.centreX() + (ballDepth - geometry.centreX()) * line.ballFollow() + push;
        double behind = blended(line.defendingBehindBall(), line.attackingBehindBall(), possessionShare);
        double maximum = blended(line.defendingMaximum(), line.attackingMaximum(), possessionShare) + raise;
        double highest = Math.min(maximum, ballDepth - behind);
        double goalSide = Math.max(ballDepth - line.goalSideMargin(), line.floor());
        double lowest = Math.min(line.minimum(), goalSide);
        double ceiling = Math.max(lowest, highest);
        double length = lengthFor(possessionShare);
        return PitchGeometry.clamp(centre - length / 2, lowest, ceiling);
    }

    public double dropFor(PitchAgents agents, MatchSide side, double possessionShare, double length) {
        BlockConfig.Balance balance = config.balance();
        double reference = balance.referenceDepthShare();
        double meanDepthShare = meanDepthShareOf(agents, side, reference);
        double compensation = blended(balance.defendingCompensation(), balance.attackingCompensation(),
                possessionShare);
        return compensation * (meanDepthShare - reference) * length;
    }

    public double droppedBy(double drop, double lineDepth) {
        return Math.max(config.line().floor(), lineDepth - drop);
    }

    private double meanDepthShareOf(PitchAgents agents, MatchSide side, double whenNobody) {
        return agents.onSide(side).stream()
                .filter(agent -> !agent.isGoalkeeper())
                .mapToDouble(PitchAgents.Agent::depthShare)
                .average()
                .orElse(whenNobody);
    }

    private double blended(double defending, double attacking, double possessionShare) {
        return defending + (attacking - defending) * possessionShare;
    }
}
