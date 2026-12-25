package org.tasktelemetry.matchsimulator.engine.agents.ball;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.decision.PassOption;
import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.shot.ShotOutcomeDrawer;
import org.tasktelemetry.matchsimulator.engine.agents.shot.ShotTaker;
import org.tasktelemetry.matchsimulator.engine.config.agents.BallConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.ChanceConfig;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;

public final class Kicker {

    private final BallConfig.Flight config;
    private final ChanceConfig.Shooting shooting;
    private final OffsideLine offsideLine;
    private final AbilitySheet abilities;
    private final MatchRandom random;
    private final PitchGeometry geometry;

    public Kicker(BallConfig.Flight config, ChanceConfig.Shooting shooting, OffsideLine offsideLine,
            AbilitySheet abilities, MatchRandom random, PitchGeometry geometry) {
        this.geometry = geometry;
        this.shooting = shooting;
        this.config = config;
        this.offsideLine = offsideLine;
        this.abilities = abilities;
        this.random = random;
    }

    public void deliver(BallInPlay ball, PitchAgents.Agent passer, PassOption option,
            AgentEventRecorder.Origin origin, List<PitchAgents.Agent> offside) {
        double distance = PitchGeometry.distance(passer.x(), passer.y(), option.x(), option.y());
        double arrival = option.cross() ? config.crossArrivalSpeed() : config.passArrivalSpeed();
        double needed = Math.sqrt(arrival * arrival + 2 * (config.deceleration() + config.arrivalSlack()) * distance);
        double speed = Math.min(needed, config.maximumSpeed());
        double spread = option.cross() ? config.crossError() : config.passError();
        double skill = abilities.of(passer).passing();
        double error = signedDraw() * spread * (1 - config.errorSkillGain() * skill) * distance;
        double length = Math.max(distance, 1);
        double aimX = option.x() - (option.y() - passer.y()) / length * error;
        double aimY = option.y() + (option.x() - passer.x()) / length * error;
        double apex = apexOf(option, distance);
        BallFlight.Kind kind = option.cross() ? BallFlight.Kind.CROSS : BallFlight.Kind.PASS;
        BallFlight.Delivery delivery = new BallFlight.Delivery(kind, origin, passer, option.receiver(), offside,
                null, null);
        double aimDistance = PitchGeometry.distance(passer.x(), passer.y(), aimX, aimY);
        double scale = aimDistance > 0 ? speed / aimDistance : 0;
        BallFlight flight = new BallFlight((aimX - passer.x()) * scale, (aimY - passer.y()) * scale, distance, apex,
                delivery);
        ball.release(flight, passer);
    }

    public void shoot(BallInPlay ball, PitchAgents.Agent shooter, ShotTaker.Shot shot,
            AgentEventRecorder.Origin origin, PitchAgents.Agent assistant) {
        double toTarget = PitchGeometry.distance(ball.x(), ball.y(), shot.targetX(), shot.targetY());
        double distance = Math.max(1, toTarget);
        boolean header = shot.profile().kind() == ShotKind.HEADER;
        double speed = header ? shooting.headerSpeed() : shooting.footSpeed();
        double scale = speed / distance;
        double apex = shot.result() == ShotOutcomeDrawer.Result.OFF_TARGET ? shooting.missApex() : 0;
        List<PitchAgents.Agent> nobodyOffside = List.of();
        BallFlight.Delivery delivery = new BallFlight.Delivery(BallFlight.Kind.SHOT, origin, shooter, null,
                nobodyOffside, shot, assistant);
        BallFlight flight = new BallFlight((shot.targetX() - ball.x()) * scale, (shot.targetY() - ball.y()) * scale,
                distance, apex, delivery);
        ball.release(flight, shooter);
    }

    public List<PitchAgents.Agent> offsideAtTheKick(PitchAgents agents, PitchAgents.Agent passer) {
        return offsideLine.beyondTheLine(agents, passer);
    }

    public void clear(BallInPlay ball, PitchAgents.Agent defender) {
        double forward = geometry.forward(defender.side(), config.clearanceDistance());
        double sideways = signedDraw() * config.clearanceSpread();
        double length = Math.sqrt(forward * forward + sideways * sideways);
        double scale = config.clearanceSpeed() / length;
        ball.flight().redirect(forward * scale, sideways * scale, length, config.clearanceApex());
        ball.flight().touch(defender);
        ball.touchedBy(defender);
    }

    public void deflect(BallInPlay ball, PitchAgents.Agent defender) {
        BallFlight flight = ball.flight();
        double scatterX = signedDraw() * config.deflectionScatter();
        double scatterY = signedDraw() * config.deflectionScatter();
        double velocityX = flight.velocityX() * config.deflectionRebound() + scatterX;
        double velocityY = flight.velocityY() * config.deflectionRebound() + scatterY;
        flight.redirect(velocityX, velocityY, 0, 0);
        flight.markDeflected();
        ball.touchedBy(defender);
    }

    private double apexOf(PassOption option, double distance) {
        double natural = Math.min(config.highestApex(), config.apexPerSquareMetre() * distance * distance);
        if (option.cross()) {
            return Math.max(config.lowestCrossApex(), natural);
        }
        return option.high() ? Math.max(config.lowestCrossApex(), natural) : 0;
    }

    private double signedDraw() {
        return random.nextDouble() * 2 - 1;
    }
}
