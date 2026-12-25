package org.tasktelemetry.matchsimulator.engine.agents.movement;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlan;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.config.agents.BlockConfig;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class TeamBlock {

    private final MatchSide side;
    private final PitchGeometry geometry;
    private final BlockConfig config;
    private final double stepSeconds;
    private final SidePlans plans;
    private final BackLineRule backLine;
    private double predictedX;
    private double predictedY;
    private MatchSide possession;
    private double possessionShare;
    private double rearDepth;
    private double length;
    private double width;
    private double centreY;
    private boolean placed;
    private boolean holdingTheLine;

    public TeamBlock(MatchSide side, PitchGeometry geometry, BlockConfig config, double stepSeconds,
            SidePlans plans) {
        this.side = Objects.requireNonNull(side, "block side must not be null");
        this.geometry = Objects.requireNonNull(geometry, "pitch geometry must not be null");
        this.config = Objects.requireNonNull(config, "block configuration must not be null");
        this.stepSeconds = stepSeconds;
        this.plans = Objects.requireNonNull(plans, "side plans must not be null");
        this.backLine = new BackLineRule(geometry, config, plans);
    }

    public void resumeFrom(PitchAgents agents, MatchSide ballPossession) {
        possession = Objects.requireNonNull(ballPossession, "ball possession must not be null");
        possessionShare = possession == side ? 1 : 0;
        holdingTheLine = true;
        double rearmostMan = rearmostManDepth(agents);
        double drop = dropOf(agents);
        double highestLine = highestLineDepth();
        rearDepth = Math.min(rearmostMan + drop, highestLine);
    }

    public void follow(double ballX, double ballY, double ballVelocityX, double ballVelocityY,
            MatchSide ballPossession) {
        possession = Objects.requireNonNull(ballPossession, "ball possession must not be null");
        predictBall(ballX, ballY, ballVelocityX, ballVelocityY);
        smoothPossession();
        double wantedLength = wantedLength();
        double wantedWidth = wantedWidth();
        double wantedRearDepth = wantedRearDepth();
        double wantedCentreY = wantedCentreY();
        reshape(wantedRearDepth, wantedLength, wantedWidth, wantedCentreY);
    }

    public void place(PitchAgents agents, double deepestDepthInPossession) {
        double unbalancedRear = rearDepthWithin(deepestDepthInPossession);
        double drop = dropOf(agents);
        double rear = backLine.droppedBy(drop, unbalancedRear);
        double centre = centreInsideTouchlines();
        for (PitchAgents.Agent agent : agents.all()) {
            if (agent.side() == side && !agent.isGoalkeeper()) {
                double depth = depthOf(agent, rear, deepestDepthInPossession);
                sendToSpot(agent, depth, centre);
            }
        }
    }

    private double rearmostManDepth(PitchAgents agents) {
        return agents.all().stream()
                .filter(agent -> agent.side() == side && !agent.isGoalkeeper())
                .mapToDouble(agent -> geometry.depthOf(side, agent.x()))
                .min()
                .orElse(rearDepth);
    }

    private double dropOf(PitchAgents agents) {
        double blockLength = placed ? length : wantedLength();
        return backLine.dropFor(agents, side, possessionShare, blockLength);
    }

    private double highestLineDepth() {
        return backLine.depthFor(side, geometry.length(), possessionShare);
    }

    private void predictBall(double ballX, double ballY, double velocityX, double velocityY) {
        double seconds = config.flow().ballPredictionSeconds();
        predictedX = PitchGeometry.clamp(ballX + velocityX * seconds, 0, geometry.length());
        predictedY = PitchGeometry.clamp(ballY + velocityY * seconds, 0, geometry.width());
    }

    private void smoothPossession() {
        double target = possession == side ? 1 : 0;
        double blend = placed ? stepSeconds / config.flow().possessionSmoothingSeconds() : 1;
        possessionShare += (target - possessionShare) * blend;
    }

    private double blended(double defending, double attacking) {
        return defending + (attacking - defending) * possessionShare;
    }

    private double wantedLength() {
        return backLine.lengthFor(possessionShare);
    }

    private double wantedRearDepth() {
        double ballDepth = geometry.depthOf(side, predictedX);
        double liveRearDepth = backLine.depthFor(side, ballDepth, possessionShare);
        return holdingTheLine ? heldRearDepth(liveRearDepth) : liveRearDepth;
    }

    private double heldRearDepth(double liveRearDepth) {
        holdingTheLine = possession == side && liveRearDepth < rearDepth;
        return holdingTheLine ? rearDepth : liveRearDepth;
    }

    private double wantedWidth() {
        BlockConfig.Size size = config.size();
        double ballDepth = geometry.depthOf(side, predictedX);
        double defending = ballDepth < size.nearGoalBallDepth() ? size.nearGoalWidth() : size.defendingWidth();
        GamePlan.Width shift = plans.planOf(side).width();
        double shiftedDefending = defending + shift.defendingShift();
        double shiftedAttacking = size.attackingWidth() + shift.attackingShift();
        double blendedWidth = blended(shiftedDefending, shiftedAttacking);
        return Math.max(size.minimumWidth(), blendedWidth);
    }

    private double wantedCentreY() {
        BlockConfig.Line line = config.line();
        double shift = blended(line.defendingSideShift(), line.attackingSideShift());
        return geometry.centreY() + (predictedY - geometry.centreY()) * shift;
    }

    private void reshape(double wantedRearDepth, double wantedLength, double wantedWidth, double wantedCentreY) {
        if (!placed) {
            rearDepth = wantedRearDepth;
            length = wantedLength;
            width = wantedWidth;
            centreY = wantedCentreY;
            placed = true;
            return;
        }
        BlockConfig.Flow flow = config.flow();
        rearDepth = approach(rearDepth, wantedRearDepth, flow.depthSpeed());
        length = approach(length, wantedLength, flow.resizeSpeed());
        width = approach(width, wantedWidth, flow.resizeSpeed());
        centreY = approach(centreY, wantedCentreY, flow.sideSpeed());
    }

    private double approach(double current, double wanted, double speed) {
        double step = speed * stepSeconds;
        double change = PitchGeometry.clamp(wanted - current, -step, step);
        return current + change;
    }

    private double rearDepthWithin(double deepestDepthInPossession) {
        if (possession != side) {
            return rearDepth;
        }
        double behindTheDeepest = Math.min(rearDepth, deepestDepthInPossession - length);
        return Math.max(config.line().floor(), behindTheDeepest);
    }

    private double centreInsideTouchlines() {
        double edge = width / 2 + config.line().touchlineMargin();
        return PitchGeometry.clamp(centreY, edge, geometry.width() - edge);
    }

    private double depthOf(PitchAgents.Agent agent, double rear, double deepestDepthInPossession) {
        double depth = rear + agent.depthShare() * length;
        if (isOutlet(agent)) {
            depth = heldHigh(depth);
        }
        if (possession == side) {
            depth = Math.min(depth, deepestDepthInPossession);
        }
        double margin = config.placement().goalLineMargin();
        return PitchGeometry.clamp(depth, margin, geometry.length() - margin);
    }

    private boolean isOutlet(PitchAgents.Agent agent) {
        if (agent.sector() != Role.FORWARD) {
            return false;
        }
        GamePlan.Commitment commitment = plans.planOf(side).commitment();
        return switch (commitment.outlets()) {
            case NONE -> false;
            case FAR_SIDE_FORWARDS -> isOnTheFarSide(agent);
            case ALL_FORWARDS -> true;
        };
    }

    private boolean isOnTheFarSide(PitchAgents.Agent agent) {
        double lateral = lateralShareOf(agent);
        return lateral * (predictedY - geometry.centreY()) <= 0;
    }

    private double heldHigh(double depth) {
        double missing = Math.max(0, config.placement().outletDepth() - depth);
        return depth + missing * (1 - possessionShare);
    }

    private double lateralShareOf(PitchAgents.Agent agent) {
        return side == MatchSide.HOME ? agent.widthShare() : -agent.widthShare();
    }

    private void sendToSpot(PitchAgents.Agent agent, double depth, double centre) {
        double x = geometry.xAtDepth(side, depth);
        double y = centre + lateralShareOf(agent) * width;
        double speed = speedTowards(agent, x, y);
        agent.headTo(x, y, speed);
    }

    private double speedTowards(PitchAgents.Agent agent, double x, double y) {
        BlockConfig.Placement placement = config.placement();
        double distance = PitchGeometry.distance(agent.x(), agent.y(), x, y);
        double fastest = distance > placement.recoveryDistance() ? placement.recoverySpeed() : placement.runSpeed();
        double eased = placement.easeMinimumSpeed() + placement.easeGain() * distance;
        return Math.min(eased, fastest);
    }
}
