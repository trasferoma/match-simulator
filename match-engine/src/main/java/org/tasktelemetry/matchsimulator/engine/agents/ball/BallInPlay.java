package org.tasktelemetry.matchsimulator.engine.agents.ball;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.movement.TransitionTimer;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.config.agents.BallConfig;

public final class BallInPlay {

    private final TransitionTimer transitions;
    private double x;
    private double y;
    private double previousX;
    private double previousY;
    private MatchSide possession = MatchSide.HOME;
    private boolean stopped = true;
    private PitchAgents.Agent carrier;
    private PitchAgents.Agent lastTouch;
    private PitchAgents.Agent lastPasser;
    private BallFlight flight;

    private final BallConfig.Flight physics;
    private final double stepSeconds;

    public BallInPlay(TransitionTimer transitions, BallConfig.Flight physics, double stepSeconds) {
        this.physics = physics;
        this.stepSeconds = stepSeconds;
        this.transitions = transitions;
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double previousX() {
        return previousX;
    }

    public double previousY() {
        return previousY;
    }

    public double velocityX() {
        if (carrier != null) {
            return carrier.velocityX();
        }
        return flight == null ? 0 : flight.velocityX();
    }

    public double velocityY() {
        if (carrier != null) {
            return carrier.velocityY();
        }
        return flight == null ? 0 : flight.velocityY();
    }

    public double height() {
        return flight == null ? 0 : flight.height();
    }

    public MatchSide possession() {
        return possession;
    }

    public boolean isStopped() {
        return stopped;
    }

    public PitchAgents.Agent carrier() {
        return carrier;
    }

    public boolean isCarriedBy(PitchAgents.Agent agent) {
        return carrier == agent;
    }

    public PitchAgents.Agent lastTouch() {
        return lastTouch;
    }

    public PitchAgents.Agent lastPasser() {
        return lastPasser;
    }

    public BallFlight flight() {
        return flight;
    }

    public boolean hasOpenDelivery() {
        return flight != null && flight.delivery() != null;
    }

    public void claim(MatchSide side) {
        if (side != possession) {
            possession = side;
            lastPasser = null;
            transitions.turnover(side);
        }
    }

    public void give(PitchAgents.Agent agent) {
        flight = null;
        carrier = agent;
        lastTouch = agent;
        claim(agent.side());
        followCarrier();
    }

    public void takeRestart(PitchAgents.Agent taker) {
        taker.placeAt(x, y);
        carrier = taker;
        lastTouch = taker;
    }

    public void handOver(PitchAgents.Agent successor) {
        carrier = successor;
        lastTouch = successor;
        followCarrier();
    }

    public void rememberPasser(PitchAgents.Agent passer) {
        lastPasser = passer.hasLeft() ? null : passer;
    }

    public void forgetPasser() {
        lastPasser = null;
    }

    public void release(BallFlight released, PitchAgents.Agent by) {
        carrier = null;
        flight = released;
        lastTouch = by;
        stopped = false;
    }

    public void touchedBy(PitchAgents.Agent agent) {
        lastTouch = agent;
    }

    public void stop(double atX, double atY, MatchSide restarting) {
        carrier = null;
        flight = null;
        x = atX;
        y = atY;
        previousX = atX;
        previousY = atY;
        stopped = true;
        claim(restarting);
        lastPasser = null;
    }

    public void followCarrier() {
        if (carrier != null) {
            previousX = x;
            previousY = y;
            x = carrier.x();
            y = carrier.y();
        }
    }

    public void roll() {
        previousX = x;
        previousY = y;
        double share = flight.advanceShare(stepSeconds);
        x += flight.velocityX() * stepSeconds * share;
        y += flight.velocityY() * stepSeconds * share;
        flight.slowDown(physics, stepSeconds);
    }

    public boolean hasArrived() {
        return flight != null && flight.hasArrived();
    }
}
