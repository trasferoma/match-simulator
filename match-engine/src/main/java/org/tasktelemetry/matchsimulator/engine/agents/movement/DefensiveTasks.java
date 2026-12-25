package org.tasktelemetry.matchsimulator.engine.agents.movement;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlan;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.config.agents.DefenceConfig;

public final class DefensiveTasks {

    private final DefenceConfig config;
    private final PitchGeometry geometry;
    private final ProximityRanking ranking;
    private final TransitionTimer transitions;
    private final SidePlans plans;
    private final double stepSeconds;
    private PitchAgents.Agent trackedCarrier;
    private int carrierSteps;
    private PitchAgents.Agent firstDefender;
    private PitchAgents.Agent container;
    private PitchAgents.Agent coverDefender;
    private double containX;
    private double containY;

    public DefensiveTasks(DefenceConfig config, PitchGeometry geometry, ProximityRanking ranking,
            TransitionTimer transitions, SidePlans plans, double stepSeconds) {
        this.config = Objects.requireNonNull(config, "defence configuration must not be null");
        this.geometry = Objects.requireNonNull(geometry, "pitch geometry must not be null");
        this.ranking = Objects.requireNonNull(ranking, "proximity ranking must not be null");
        this.transitions = Objects.requireNonNull(transitions, "transition timer must not be null");
        this.plans = Objects.requireNonNull(plans, "side plans must not be null");
        this.stepSeconds = stepSeconds;
    }

    public void organise(PitchAgents agents, PitchAgents.Agent carrier) {
        Objects.requireNonNull(carrier, "ball carrier must not be null");
        MatchSide defending = carrier.side().opposite();
        timeCarrier(carrier);
        agents.clearTasks();
        engageCarrier(agents, carrier, defending);
        markThreats(agents, carrier, defending);
    }

    public void organiseWithoutCarrier(PitchAgents agents, MatchSide defending) {
        Objects.requireNonNull(defending, "defending side must not be null");
        trackedCarrier = null;
        container = null;
        agents.clearTasks();
        markThreats(agents, null, defending);
    }

    private void timeCarrier(PitchAgents.Agent carrier) {
        if (carrier == trackedCarrier) {
            carrierSteps++;
            return;
        }
        trackedCarrier = carrier;
        carrierSteps = 0;
    }

    private void engageCarrier(PitchAgents agents, PitchAgents.Agent carrier, MatchSide defending) {
        Optional<PitchAgents.Agent> nearest = firstDefenderFor(agents, carrier, defending);
        if (nearest.isEmpty()) {
            return;
        }
        PitchAgents.Agent first = nearest.get();
        commit(first);
        confront(agents, first, carrier);
    }

    private void commit(PitchAgents.Agent first) {
        firstDefender = first;
        first.assignTask();
        first.actOnBall();
    }

    private Optional<PitchAgents.Agent> firstDefenderFor(PitchAgents agents, PitchAgents.Agent carrier,
            MatchSide defending) {
        double anticipation = config.pressing().anticipationSeconds();
        double leadX = carrier.x() + carrier.velocityX() * anticipation;
        double leadY = carrier.y() + carrier.velocityY() * anticipation;
        List<PitchAgents.Agent> defenders = agents.onSide(defending);
        return ranking.closest(defenders, candidate -> firstDefenderCost(candidate, leadX, leadY));
    }

    private double firstDefenderCost(PitchAgents.Agent candidate, double x, double y) {
        if (candidate.isGoalkeeper() || candidate.isBeaten()) {
            return Double.POSITIVE_INFINITY;
        }
        double distance = PitchGeometry.distance(candidate.x(), candidate.y(), x, y);
        return favouringIncumbent(candidate, firstDefender, distance);
    }

    private double favouringIncumbent(PitchAgents.Agent candidate, PitchAgents.Agent incumbent, double distance) {
        return candidate == incumbent ? distance - config.pressing().incumbentBonus() : distance;
    }

    private void confront(PitchAgents agents, PitchAgents.Agent first, PitchAgents.Agent carrier) {
        if (goesToContact(first.side(), carrier)) {
            press(first, carrier);
            sendCover(agents, carrier, first.side());
            return;
        }
        contain(first, carrier);
    }

    private boolean goesToContact(MatchSide defending, PitchAgents.Agent carrier) {
        boolean reacted = carrierSteps * stepSeconds >= config.pressing().reactionSeconds();
        double depth = geometry.depthOf(defending, carrier.x());
        GamePlan.Pressing pressing = plans.planOf(defending).pressing();
        double engageDepth = config.pressing().engageDepth() + pressing.engageDepthShift();
        boolean pressingZone = depth <= engageDepth;
        return reacted && (pressingZone || transitions.isCounterPressing(defending));
    }

    private void press(PitchAgents.Agent defender, PitchAgents.Agent carrier) {
        container = null;
        double anticipation = config.pressing().anticipationSeconds();
        double leadX = carrier.x() + carrier.velocityX() * anticipation;
        double leadY = carrier.y() + carrier.velocityY() * anticipation;
        headGoalSide(defender, leadX, leadY, config.pressing().contactGap());
    }

    private void contain(PitchAgents.Agent defender, PitchAgents.Agent carrier) {
        double gap = config.pressing().containGap();
        headGoalSide(defender, carrier.x(), carrier.y(), gap);
        if (defender != container || hasMovedAway(defender)) {
            container = defender;
            containX = defender.targetX();
            containY = defender.targetY();
        }
        defender.headTo(containX, containY, config.pressing().containSpeed());
    }

    private boolean hasMovedAway(PitchAgents.Agent defender) {
        double tolerance = config.pressing().containTolerance();
        double squaredShift = PitchGeometry.squaredDistance(containX, containY, defender.targetX(),
                defender.targetY());
        return squaredShift > tolerance * tolerance;
    }

    private void headGoalSide(PitchAgents.Agent defender, double x, double y, double gap) {
        double goalX = geometry.xAtDepth(defender.side(), 0);
        double goalY = geometry.centreY();
        double toGoal = PitchGeometry.distance(x, y, goalX, goalY);
        double share = toGoal > gap ? gap / toGoal : 1;
        double spotX = x + (goalX - x) * share;
        double spotY = y + (goalY - y) * share;
        defender.headTo(spotX, spotY, config.pressing().pressSpeed());
    }

    private void sendCover(PitchAgents agents, PitchAgents.Agent carrier, MatchSide defending) {
        double depth = geometry.depthOf(defending, carrier.x());
        if (depth >= config.pressing().coverDepth()) {
            return;
        }
        List<PitchAgents.Agent> defenders = agents.onSide(defending);
        Optional<PitchAgents.Agent> second = ranking.closest(defenders, candidate -> coverCost(candidate, carrier));
        if (second.isPresent()) {
            PitchAgents.Agent cover = second.get();
            coverDefender = cover;
            cover.assignTask();
            double gap = config.pressing().contactGap() + config.pressing().coverSpacing();
            headGoalSide(cover, carrier.x(), carrier.y(), gap);
        }
    }

    private double coverCost(PitchAgents.Agent candidate, PitchAgents.Agent carrier) {
        if (!isFree(candidate)) {
            return Double.POSITIVE_INFINITY;
        }
        double distance = PitchGeometry.distance(candidate.x(), candidate.y(), carrier.x(), carrier.y());
        if (distance >= config.pressing().coverRange()) {
            return Double.POSITIVE_INFINITY;
        }
        return favouringIncumbent(candidate, coverDefender, distance);
    }

    private boolean isFree(PitchAgents.Agent agent) {
        return !agent.isGoalkeeper() && !agent.isBeaten() && !agent.hasTask() && !agent.actsOnBall();
    }

    private void markThreats(PitchAgents agents, PitchAgents.Agent carrier, MatchSide defending) {
        int marked = config.marking().markedThreats();
        MatchSide attacking = defending.opposite();
        List<PitchAgents.Agent> attackers = agents.onSide(attacking);
        for (int rank = 0; rank < marked; rank++) {
            Optional<PitchAgents.Agent> mostDangerous = ranking.closest(attackers,
                    candidate -> threatCost(candidate, carrier, defending));
            if (mostDangerous.isEmpty()) {
                return;
            }
            PitchAgents.Agent threat = mostDangerous.get();
            threat.assignTask();
            assignMarker(agents, threat, defending);
        }
    }

    private double threatCost(PitchAgents.Agent candidate, PitchAgents.Agent carrier, MatchSide defending) {
        boolean eligible = !candidate.isGoalkeeper() && !candidate.hasTask() && candidate != carrier;
        return eligible ? -dangerOf(candidate, defending) : Double.POSITIVE_INFINITY;
    }

    private double dangerOf(PitchAgents.Agent threat, MatchSide defending) {
        double nearness = geometry.length() - geometry.depthOf(defending, threat.x());
        double centreY = geometry.centreY();
        double offCentre = Math.abs(threat.y() - centreY) / centreY;
        return nearness * (1 - config.marking().widePenalty() * offCentre);
    }

    private void assignMarker(PitchAgents agents, PitchAgents.Agent threat, MatchSide defending) {
        List<PitchAgents.Agent> defenders = agents.onSide(defending);
        Optional<PitchAgents.Agent> marker = ranking.closest(defenders,
                candidate -> markerCost(candidate, threat, defending));
        if (marker.isPresent()) {
            PitchAgents.Agent chosen = marker.get();
            chosen.assignTask();
            agents.assignMarking(chosen, threat);
            shadow(chosen, threat);
        }
    }

    private double markerCost(PitchAgents.Agent candidate, PitchAgents.Agent threat, MatchSide defending) {
        if (!isFree(candidate)) {
            return Double.POSITIVE_INFINITY;
        }
        double radius = markingRadiusFor(threat, defending);
        double spotGap = PitchGeometry.squaredDistance(candidate.targetX(), candidate.targetY(), threat.x(),
                threat.y());
        if (spotGap > radius * radius) {
            return Double.POSITIVE_INFINITY;
        }
        double distance = PitchGeometry.distance(candidate.x(), candidate.y(), threat.x(), threat.y());
        boolean beaten = geometry.depthOf(defending, candidate.x()) > geometry.depthOf(defending, threat.x());
        double penalty = beaten ? config.marking().beatenPenalty() : 0;
        double bonus = candidate.isMarking(threat) ? config.marking().incumbentBonus() : 0;
        return distance + penalty - bonus;
    }

    private double markingRadiusFor(PitchAgents.Agent threat, MatchSide defending) {
        boolean nearTheBox = geometry.depthOf(defending, threat.x()) < config.marking().boxThreatDepth();
        return nearTheBox ? config.marking().boxRadius() : config.marking().radius();
    }

    private void shadow(PitchAgents.Agent marker, PitchAgents.Agent threat) {
        DefenceConfig.Marking marking = config.marking();
        double leadX = threat.x() + threat.velocityX() * marking.anticipationSeconds();
        double leadY = threat.y() + threat.velocityY() * marking.anticipationSeconds();
        double goalX = geometry.xAtDepth(marker.side(), 0);
        double goalY = geometry.centreY();
        double toGoal = PitchGeometry.distance(leadX, leadY, goalX, goalY);
        double share = toGoal > marking.goalSideGap() ? marking.goalSideGap() / toGoal : 1;
        double goalSideX = leadX + (goalX - leadX) * share;
        double goalSideY = leadY + (goalY - leadY) * share;
        double threatDepth = geometry.depthOf(marker.side(), threat.x());
        double tightness = threatDepth < marking.boxThreatDepth() ? 1 : marking.tightness();
        double x = marker.targetX() + (goalSideX - marker.targetX()) * tightness;
        double y = marker.targetY() + (goalSideY - marker.targetY()) * tightness;
        followThreat(marker, x, y, threatDepth);
    }

    private void followThreat(PitchAgents.Agent marker, double x, double y, double threatDepth) {
        DefenceConfig.Marking marking = config.marking();
        if (threatDepth < marking.dangerousDepth()) {
            marker.sprint();
            marker.headTo(x, y, marking.urgentSpeed());
            return;
        }
        marker.headTo(x, y, marking.easySpeed());
    }
}
