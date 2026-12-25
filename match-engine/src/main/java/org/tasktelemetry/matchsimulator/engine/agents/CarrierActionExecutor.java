package org.tasktelemetry.matchsimulator.engine.agents;

import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.agents.ball.BallInPlay;
import org.tasktelemetry.matchsimulator.engine.agents.ball.Kicker;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OutOfPlayRule;
import org.tasktelemetry.matchsimulator.engine.agents.ball.RestartRunner;
import org.tasktelemetry.matchsimulator.engine.agents.decision.CarrierDecider;
import org.tasktelemetry.matchsimulator.engine.agents.decision.FreeKickDecider;
import org.tasktelemetry.matchsimulator.engine.agents.decision.PassOption;
import org.tasktelemetry.matchsimulator.engine.agents.duel.CarrierIntent;
import org.tasktelemetry.matchsimulator.engine.agents.duel.TakeOnResolver;
import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.event.PhaseTracker;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.rules.FoulSanctioner;
import org.tasktelemetry.matchsimulator.engine.agents.rules.InjuryHandler;
import org.tasktelemetry.matchsimulator.engine.agents.shot.ShotTaker;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;

final class CarrierActionExecutor {

    record Tools(CarrierDecider decider, TakeOnResolver takeOns, Kicker kicker, ShotTaker shots,
            RestartRunner restarts, FreeKickDecider freeKicks, FoulSanctioner fouls, InjuryHandler injuries) {
    }

    private final BallInPlay ball;
    private final AgentEventRecorder recorder;
    private final PhaseTracker phases;
    private final Tools tools;

    CarrierActionExecutor(BallInPlay ball, AgentEventRecorder recorder, PhaseTracker phases, Tools tools) {
        this.ball = ball;
        this.recorder = recorder;
        this.phases = phases;
        this.tools = tools;
    }

    void play(PitchAgents agents, int step) {
        PitchAgents.Agent carrier = ball.carrier();
        ball.followCarrier();
        if (endedATakeOn(agents, carrier, step)) {
            return;
        }
        PlayPhase phase = phases.phaseOf(carrier.side());
        CarrierIntent.Urge urge = tools.takeOns().urgeOf(carrier, step);
        Optional<CarrierDecider.Choice> choice = tools.decider().decide(agents, carrier, phase, step, urge);
        if (choice.isPresent()) {
            act(agents, carrier, choice.get());
        }
    }

    void takeRestart(PitchAgents agents) {
        PitchAgents.Agent taker = tools.restarts().taker();
        OutOfPlayRule.RestartKind kind = tools.restarts().complete();
        ball.takeRestart(taker);
        switch (kind) {
            case PENALTY -> takePenalty(agents, taker);
            case FREE_KICK -> takeFreeKick(agents, taker);
            case CORNER -> crossFromRestart(agents, taker, EventType.CORNER_KICK, false);
            case GOAL_KICK -> passFromRestart(agents, taker, EventType.GOAL_KICK, false);
            case OFFSIDE_FREE_KICK -> passFromRestart(agents, taker, EventType.OFFSIDE_FREE_KICK, true);
            case KICK_OFF -> deliverRestart(agents, taker, true);
            case KICK_OFF_AFTER_GOAL -> {
                recorder.kickOffAfterGoal(taker.side());
                deliverRestart(agents, taker, true);
            }
            case THROW_IN -> throwIn(agents, taker);
        }
    }

    private void throwIn(PitchAgents agents, PitchAgents.Agent taker) {
        List<PitchAgents.Agent> comingShort = tools.restarts().comingShort();
        PassOption pass = tools.decider().throwInPass(agents, taker, comingShort);
        List<PitchAgents.Agent> nobodyOffside = List.of();
        deliver(taker, pass, nobodyOffside);
    }

    private void takePenalty(PitchAgents agents, PitchAgents.Agent taker) {
        AgentEventRecorder.Origin origin = recorder.originOf(taker.side());
        ShotTaker.Shot shot = tools.shots().preparePenalty(agents, taker);
        kick(taker, shot, origin);
    }

    private void takeFreeKick(PitchAgents agents, PitchAgents.Agent taker) {
        switch (tools.freeKicks().choose(taker)) {
            case SHOT -> shoot(agents, taker, ShotKind.DIRECT_FREE_KICK);
            case CROSS -> crossFromRestart(agents, taker, EventType.FREE_KICK_CROSS, true);
            case PASS -> passFromRestart(agents, taker, EventType.FREE_KICK, true);
        }
    }

    private void crossFromRestart(PitchAgents agents, PitchAgents.Agent taker, EventType opening,
            boolean offsideApplies) {
        recorder.restartTaken(opening, taker);
        PassOption cross = tools.decider().cornerPass(agents, taker);
        List<PitchAgents.Agent> offside = offsideAmong(agents, taker, offsideApplies);
        deliver(taker, cross, offside);
    }

    private void passFromRestart(PitchAgents agents, PitchAgents.Agent taker, EventType opening,
            boolean offsideApplies) {
        recorder.restartTaken(opening, taker);
        deliverRestart(agents, taker, offsideApplies);
    }

    private void deliverRestart(PitchAgents agents, PitchAgents.Agent taker, boolean offsideApplies) {
        PassOption pass = tools.decider().restartPass(agents, taker);
        List<PitchAgents.Agent> offside = offsideAmong(agents, taker, offsideApplies);
        deliver(taker, pass, offside);
    }

    private List<PitchAgents.Agent> offsideAmong(PitchAgents agents, PitchAgents.Agent taker,
            boolean offsideApplies) {
        return offsideApplies ? tools.kicker().offsideAtTheKick(agents, taker) : List.of();
    }

    private boolean endedATakeOn(PitchAgents agents, PitchAgents.Agent carrier, int step) {
        Optional<TakeOnResolver.Outcome> outcome = tools.takeOns().resolve(carrier, step);
        if (outcome.isEmpty()) {
            return false;
        }
        PitchAgents.Agent defender = outcome.get().defender();
        TakeOnResolver.Result result = outcome.get().result();
        Optional<FoulSeverity> foul = tools.fouls().penalise(agents, defender, carrier, result);
        if (foul.isPresent()) {
            tools.injuries().afterFoul(carrier, foul.get());
            endThePossession();
            return true;
        }
        tools.injuries().afterChallenge(carrier, defender);
        return switch (result) {
            case BALL_WON -> {
                loseTheBall(carrier, defender);
                yield true;
            }
            case BEATEN -> {
                recorder.dribbled(carrier);
                tools.decider().startAfresh();
                yield true;
            }
            case HELD_OFF -> false;
        };
    }

    private void loseTheBall(PitchAgents.Agent carrier, PitchAgents.Agent defender) {
        AgentEventRecorder.Origin origin = recorder.originOf(carrier.side());
        ball.give(defender);
        phases.playDeveloped();
        recorder.tackled(defender, origin);
    }

    private void act(PitchAgents agents, PitchAgents.Agent carrier, CarrierDecider.Choice choice) {
        switch (choice) {
            case CarrierDecider.Choice.Pass pass -> {
                List<PitchAgents.Agent> offside = tools.kicker().offsideAtTheKick(agents, carrier);
                deliver(carrier, pass.option(), offside);
            }
            case CarrierDecider.Choice.Shoot ignored -> shoot(agents, carrier, ShotKind.FOOT);
        }
    }

    private void deliver(PitchAgents.Agent passer, PassOption option, List<PitchAgents.Agent> offside) {
        AgentEventRecorder.Origin origin = recorder.originOf(passer.side());
        tools.kicker().deliver(ball, passer, option, origin, offside);
        endThePossession();
    }

    private void shoot(PitchAgents agents, PitchAgents.Agent shooter, ShotKind kind) {
        AgentEventRecorder.Origin origin = recorder.originOf(shooter.side());
        ShotTaker.Shot shot = tools.shots().prepare(agents, shooter, kind, origin.phase());
        kick(shooter, shot, origin);
    }

    private void kick(PitchAgents.Agent shooter, ShotTaker.Shot shot, AgentEventRecorder.Origin origin) {
        PitchAgents.Agent passer = ball.lastPasser();
        tools.kicker().shoot(ball, shooter, shot, origin, passer);
        endThePossession();
    }

    private void endThePossession() {
        tools.takeOns().forget();
        tools.decider().forgetCarrier();
    }
}
