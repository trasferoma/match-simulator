package org.tasktelemetry.matchsimulator.engine.agents.ball;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.shot.ShotTaker;
import org.tasktelemetry.matchsimulator.engine.config.agents.BallConfig;

public final class BallFlight {

    public enum Kind {
        PASS,
        CROSS,
        SHOT
    }

    public record Delivery(Kind kind, AgentEventRecorder.Origin origin, PitchAgents.Agent author,
            PitchAgents.Agent receiver, List<PitchAgents.Agent> offside, ShotTaker.Shot shot,
            PitchAgents.Agent assistant) {

        public Delivery {
            Objects.requireNonNull(kind, "delivery kind must not be null");
            Objects.requireNonNull(origin, "delivery origin must not be null");
            Objects.requireNonNull(author, "delivery author must not be null");
            offside = List.copyOf(offside);
        }
    }

    public record SecondBall(AgentEventRecorder.Origin origin, PitchAgents.Agent toucher,
            List<PitchAgents.Agent> offside) {

        public SecondBall {
            Objects.requireNonNull(origin, "second ball origin must not be null");
            Objects.requireNonNull(toucher, "second ball toucher must not be null");
            offside = List.copyOf(offside);
        }
    }

    private final List<PitchAgents.Agent> touched = new ArrayList<>();
    private double velocityX;
    private double velocityY;
    private double length;
    private double apex;
    private double travelled;
    private Delivery delivery;
    private boolean reachedArea;
    private boolean deflected;
    private SecondBall secondBall;

    public BallFlight(double velocityX, double velocityY, double length, double apex, Delivery delivery) {
        this.velocityX = velocityX;
        this.velocityY = velocityY;
        this.length = length;
        this.apex = apex;
        this.delivery = delivery;
    }

    public double velocityX() {
        return velocityX;
    }

    public double velocityY() {
        return velocityY;
    }

    public double speed() {
        return Math.sqrt(velocityX * velocityX + velocityY * velocityY);
    }

    public double travelled() {
        return travelled;
    }

    public double height() {
        if (apex == 0 || travelled >= length) {
            return 0;
        }
        double offset = 2 * travelled / length - 1;
        return apex * (1 - offset * offset);
    }

    public Delivery delivery() {
        return delivery;
    }

    public boolean carries(Kind kind) {
        return delivery != null && delivery.kind() == kind;
    }

    public void enterArea() {
        reachedArea = true;
    }

    public boolean hasReachedArea() {
        return reachedArea;
    }

    public void markDeflected() {
        deflected = true;
    }

    public boolean isDeflected() {
        return deflected;
    }

    public void conclude() {
        delivery = null;
    }

    public void leaveSecondBall(SecondBall loose) {
        secondBall = loose;
    }

    public SecondBall secondBall() {
        return secondBall;
    }

    public boolean isOffsideOnTheSecondBall(PitchAgents.Agent agent) {
        return secondBall != null && secondBall.offside().contains(agent);
    }

    public void touch(PitchAgents.Agent agent) {
        touched.add(agent);
    }

    public boolean hasTouched(PitchAgents.Agent agent) {
        return touched.contains(agent);
    }

    public boolean canBeReachedBy(PitchAgents.Agent agent) {
        boolean isAuthor = delivery != null && delivery.author() == agent;
        return !isAuthor && !hasTouched(agent);
    }

    public void redirect(double newVelocityX, double newVelocityY, double newLength, double newApex) {
        velocityX = newVelocityX;
        velocityY = newVelocityY;
        length = newLength;
        apex = newApex;
        travelled = 0;
    }

    double advanceShare(double stepSeconds) {
        double stepLength = speed() * stepSeconds;
        boolean landsOnTarget = carries(Kind.SHOT) && travelled + stepLength > length;
        double share = landsOnTarget ? (length - travelled) / stepLength : 1;
        travelled = landsOnTarget ? length : travelled + stepLength;
        return share;
    }

    boolean hasArrived() {
        return travelled >= length;
    }

    void slowDown(BallConfig.Flight config, double stepSeconds) {
        if (carries(Kind.SHOT)) {
            return;
        }
        double speed = speed();
        double slowing = (config.deceleration() + config.drag() * speed) * stepSeconds;
        double scale = speed <= slowing ? 0 : (speed - slowing) / speed;
        velocityX *= scale;
        velocityY *= scale;
        if (speed < config.slowSpeed()) {
            apex = 0;
            touched.clear();
        }
    }
}
