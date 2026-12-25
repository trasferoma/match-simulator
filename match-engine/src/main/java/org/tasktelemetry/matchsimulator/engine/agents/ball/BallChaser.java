package org.tasktelemetry.matchsimulator.engine.agents.ball;

import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.movement.ProximityRanking;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.BallConfig;

public final class BallChaser {

    private final PitchGeometry geometry;
    private final BallConfig config;
    private final ProximityRanking ranking;
    private final PlayerMotion motion;
    private final double[] forecastX;
    private final double[] forecastY;

    public BallChaser(PitchGeometry geometry, BallConfig config, ProximityRanking ranking, PlayerMotion motion) {
        this.geometry = geometry;
        this.config = config;
        this.ranking = ranking;
        this.motion = motion;
        this.forecastX = new double[config.control().forecasts()];
        this.forecastY = new double[config.control().forecasts()];
    }

    public void chase(PitchAgents agents, BallInPlay ball) {
        BallFlight flight = ball.flight();
        if (flight == null || flight.carries(BallFlight.Kind.SHOT)) {
            return;
        }
        forecast(ball, flight);
        sendFirstOf(agents, MatchSide.HOME);
        sendFirstOf(agents, MatchSide.AWAY);
        BallFlight.Delivery delivery = flight.delivery();
        if (delivery != null && delivery.receiver() != null) {
            PitchAgents.Agent receiver = delivery.receiver();
            send(receiver);
        }
    }

    private void forecast(BallInPlay ball, BallFlight flight) {
        double seconds = config.control().forecastSeconds();
        double x = ball.x();
        double y = ball.y();
        double velocityX = flight.velocityX();
        double velocityY = flight.velocityY();
        for (int index = 0; index < forecastX.length; index++) {
            double speed = Math.sqrt(velocityX * velocityX + velocityY * velocityY);
            double slowing = (config.flight().deceleration() + config.flight().drag() * speed) * seconds;
            double scale = speed <= slowing ? 0 : (speed - slowing) / speed;
            x = PitchGeometry.clamp(x + velocityX * seconds, 0, geometry.length());
            y = PitchGeometry.clamp(y + velocityY * seconds, 0, geometry.width());
            velocityX *= scale;
            velocityY *= scale;
            forecastX[index] = x;
            forecastY[index] = y;
        }
    }

    private void sendFirstOf(PitchAgents agents, MatchSide side) {
        List<PitchAgents.Agent> chasers = agents.onSide(side);
        Optional<PitchAgents.Agent> first = ranking.closest(chasers, this::arrivalCost);
        if (first.isPresent()) {
            PitchAgents.Agent chaser = first.get();
            send(chaser);
        }
    }

    private double arrivalCost(PitchAgents.Agent candidate) {
        if (candidate.isGoalkeeper() && !canClaim(candidate)) {
            return Double.POSITIVE_INFINITY;
        }
        int index = arrivalIndex(candidate);
        double distance = PitchGeometry.distance(candidate.x(), candidate.y(), forecastX[index], forecastY[index]);
        return index * geometry.length() + distance;
    }

    private boolean canClaim(PitchAgents.Agent keeper) {
        int last = forecastX.length - 1;
        double depth = geometry.depthOf(keeper.side(), forecastX[last]);
        double centreY = geometry.centreY();
        double offCentre = Math.abs(forecastY[last] - centreY);
        return depth < config.control().keeperClaimDepth() && offCentre < config.control().keeperClaimWidth();
    }

    private int arrivalIndex(PitchAgents.Agent candidate) {
        double pace = motion.topSpeed(candidate) * config.control().chasePlanningShare();
        for (int index = 0; index < forecastX.length; index++) {
            double seconds = (index + 1) * config.control().forecastSeconds();
            double reach = pace * seconds + config.control().reach();
            if (PitchGeometry.squaredDistance(candidate.x(), candidate.y(), forecastX[index],
                    forecastY[index]) <= reach * reach) {
                return index;
            }
        }
        return forecastX.length - 1;
    }

    private void send(PitchAgents.Agent chaser) {
        int index = arrivalIndex(chaser);
        double overshoot = config.control().chaseOvershoot();
        double x = forecastX[index] + (forecastX[index] - chaser.x()) * overshoot;
        double y = forecastY[index] + (forecastY[index] - chaser.y()) * overshoot;
        double speed = motion.topSpeed(chaser);
        chaser.actOnBall();
        chaser.sprint();
        chaser.headTo(x, y, speed);
    }
}
