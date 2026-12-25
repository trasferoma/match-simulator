package org.tasktelemetry.matchsimulator.engine.agents;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.PlayableMatch;
import org.tasktelemetry.matchsimulator.engine.agents.ball.BallFlight;
import org.tasktelemetry.matchsimulator.engine.agents.ball.BallInPlay;
import org.tasktelemetry.matchsimulator.engine.agents.ball.BallChaser;
import org.tasktelemetry.matchsimulator.engine.agents.ball.FlightResolver;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OffsideLine;
import org.tasktelemetry.matchsimulator.engine.agents.ball.RestartRunner;
import org.tasktelemetry.matchsimulator.engine.agents.decision.CarrierDecider;
import org.tasktelemetry.matchsimulator.engine.agents.decision.SupportRunPlanner;
import org.tasktelemetry.matchsimulator.engine.agents.duel.TakeOnResolver;
import org.tasktelemetry.matchsimulator.engine.agents.event.AgentEventRecorder;
import org.tasktelemetry.matchsimulator.engine.agents.energy.RunningEnergy;
import org.tasktelemetry.matchsimulator.engine.agents.event.ZoneLocator;
import org.tasktelemetry.matchsimulator.engine.agents.intervention.InterventionHandler;
import org.tasktelemetry.matchsimulator.engine.agents.movement.DefensiveTasks;
import org.tasktelemetry.matchsimulator.engine.agents.movement.OffBallPacer;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.movement.SpotHoldingRule;
import org.tasktelemetry.matchsimulator.engine.agents.movement.TeamBlock;
import org.tasktelemetry.matchsimulator.engine.agents.movement.TransitionTimer;
import org.tasktelemetry.matchsimulator.engine.agents.rules.InjuryHandler;
import org.tasktelemetry.matchsimulator.engine.agents.rules.MatchSchedule;
import org.tasktelemetry.matchsimulator.engine.agents.rules.ShootoutRunner;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.shot.KeeperPositioner;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.intervention.PreviewVerdict;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.FatigueUpdate;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;

final class AgentMatch implements PlayableMatch {

    record State(PitchAgents agents, BallInPlay ball, AgentEventRecorder recorder, TransitionTimer transitions) {
    }

    record Shape(TeamBlock home, TeamBlock away, OffsideLine offsideLine, SpotHoldingRule spotHolding,
            DefensiveTasks defence, SupportRunPlanner supportRuns, OffBallPacer offBallPacer) {
    }

    record BallActors(CarrierDecider decider, BallChaser chaser, FlightResolver flights, RestartRunner restarts,
            KeeperPositioner keepers, TakeOnResolver takeOns, CarrierActionExecutor carrierActions) {
    }

    record Ground(PitchGeometry geometry, PlayerMotion motion, ZoneLocator locator,
            double circulationSeconds, MatchSchedule schedule) {
    }

    record Management(InterventionHandler interventions, RunningEnergy energy, InjuryHandler injuries,
            ShootoutRunner shootout) {
    }

    private final PitchAgents agents;
    private final BallInPlay ball;
    private final AgentEventRecorder recorder;
    private final TransitionTimer transitions;
    private final Shape shape;
    private final BallActors actors;
    private final Ground ground;
    private final Management management;
    private int step;

    AgentMatch(State state, Shape shape, BallActors actors, Ground ground, Management management) {
        this.agents = state.agents();
        this.ball = state.ball();
        this.recorder = state.recorder();
        this.transitions = state.transitions();
        this.shape = shape;
        this.actors = actors;
        this.ground = ground;
        this.management = management;
    }

    @Override
    public void step() {
        if (isFinished()) {
            throw new IllegalStateException("the match is over, there is nothing left to play");
        }
        int recorded = recorder.eventCount();
        while (recorder.eventCount() == recorded) {
            advance();
            boolean isBallLive = isBallLive();
            management.interventions().settle(agents, isBallLive);
        }
    }

    @Override
    public InterventionResult apply(Intervention intervention) {
        Objects.requireNonNull(intervention, "intervention must not be null");
        boolean isBallLive = isBallLive();
        return management.interventions().request(agents, intervention, isBallLive);
    }

    @Override
    public List<PreviewVerdict> previewInterventions(List<Intervention> requests) {
        Objects.requireNonNull(requests, "requests must not be null");
        return management.interventions().preview(requests);
    }

    @Override
    public boolean isFinished() {
        return recorder.period().isOver();
    }

    @Override
    public boolean isBallLive() {
        if (!recorder.period().isPlayed()) {
            return false;
        }
        if (ball.isStopped()) {
            return actors.restarts().isPenaltyPending();
        }
        BallFlight flight = ball.flight();
        boolean dangerous = flight != null
                && (flight.carries(BallFlight.Kind.CROSS) || flight.carries(BallFlight.Kind.SHOT));
        double depthToGoalLine = ground.geometry().length() - ground.geometry().depthOf(ball.possession(), ball.x());
        return dangerous || ground.locator().isInsideArea(depthToGoalLine, ball.y());
    }

    @Override
    public List<MatchEvent> events() {
        return recorder.events();
    }

    private void advance() {
        MatchPeriod period = recorder.period();
        if (period == MatchPeriod.SHOOTOUT) {
            management.shootout().step(agents);
            return;
        }
        if (period == MatchPeriod.BEFORE_KICK_OFF || period.isBreak()) {
            MatchSchedule.Opening opening = ground.schedule().openingAfter(period);
            kickOff(opening);
            return;
        }
        playOneStep();
        tireWhenDue();
        closeOpenPlay();
        treatTheInjured();
        announceStoppageWhenDue();
        endPeriodWhenTimeIsUp();
    }

    private void kickOff(MatchSchedule.Opening opening) {
        actors.restarts().lineUpForKickOff(agents, opening.kickingOff());
        recorder.startPeriod(opening.period(), opening.event());
    }

    private void playOneStep() {
        beginStep();
        if (actors.restarts().isPending()) {
            awaitTheRestart();
            return;
        }
        moveTheBlocks();
        runIntoSpace();
        attendTheBall();
        holdSpots();
        defend();
        contestTheCarrier();
        guardTheGoals();
        easeOffAwayFromTheBall();
        movePlayers();
        playTheBall();
    }

    private void awaitTheRestart() {
        countTheWait();
        movePlayers();
        if (actors.restarts().isReady(agents)) {
            resumeTheBlocks();
            takeTheRestart();
        }
    }

    private void countTheWait() {
        actors.restarts().await(agents);
    }

    private void resumeTheBlocks() {
        MatchSide restarting = ball.possession();
        shape.home().resumeFrom(agents, restarting);
        shape.away().resumeFrom(agents, restarting);
    }

    private void takeTheRestart() {
        actors.carrierActions().takeRestart(agents);
    }

    private void beginStep() {
        step++;
        recorder.tick();
        transitions.advance();
        agents.clearInvolvement();
        agents.recoverTheBeaten();
    }

    private void holdSpots() {
        shape.spotHolding().apply(agents, ball.x(), ball.y(), ball.possession());
    }

    private void guardTheGoals() {
        actors.keepers().position(agents, ball);
    }

    private void easeOffAwayFromTheBall() {
        shape.offBallPacer().apply(agents, ball.x(), ball.y());
    }

    private void movePlayers() {
        for (PitchAgents.Agent agent : agents.all()) {
            ground.motion().advance(agent);
            if (!actors.restarts().isCelebrating(agent)) {
                management.energy().run(agent);
            }
            management.injuries().run(agent);
        }
    }

    private void moveTheBlocks() {
        move(shape.home(), MatchSide.HOME);
        move(shape.away(), MatchSide.AWAY);
    }

    private void move(TeamBlock block, MatchSide side) {
        block.follow(ball.x(), ball.y(), ball.velocityX(), ball.velocityY(), ball.possession());
        double deepest = shape.offsideLine().depthFor(agents, side, ball.x());
        block.place(agents, deepest);
    }

    private void runIntoSpace() {
        shape.supportRuns().apply(agents, ball.possession(), ball.x(), step);
    }

    private void attendTheBall() {
        PitchAgents.Agent carrier = ball.carrier();
        if (carrier != null) {
            carrier.actOnBall();
            actors.decider().steer(agents, carrier, step);
            return;
        }
        actors.chaser().chase(agents, ball);
    }

    private void defend() {
        PitchAgents.Agent carrier = ball.carrier();
        if (carrier != null) {
            shape.defence().organise(agents, carrier);
            return;
        }
        MatchSide defending = ball.possession().opposite();
        shape.defence().organiseWithoutCarrier(agents, defending);
    }

    private void contestTheCarrier() {
        PitchAgents.Agent carrier = ball.carrier();
        if (carrier != null) {
            actors.takeOns().engage(agents, carrier, step);
        } else {
            actors.takeOns().forget();
        }
        actors.takeOns().holdBeaten(agents);
    }

    private void playTheBall() {
        if (ball.carrier() != null) {
            actors.carrierActions().play(agents, step);
            return;
        }
        ball.roll();
        actors.flights().resolve(agents, ball);
    }

    private void closeOpenPlay() {
        PitchAgents.Agent carrier = ball.carrier();
        if (carrier != null && recorder.playedSecondsWithoutEvents() >= ground.circulationSeconds()) {
            recorder.circulated(carrier);
        }
        recorder.publishIfDue();
    }

    private void treatTheInjured() {
        boolean isBallLive = isBallLive();
        management.injuries().treat(agents, isBallLive);
    }

    private void announceStoppageWhenDue() {
        if (!recorder.isStoppageDue()) {
            return;
        }
        List<MatchEvent> played = recorder.events();
        MatchPeriod period = recorder.period();
        int minutes = ground.schedule().stoppageMinutesOf(played, period);
        recorder.announceStoppage(minutes);
    }

    private void endPeriodWhenTimeIsUp() {
        boolean kickUnderWay = ball.hasOpenDelivery() || actors.restarts().isPenaltyPending();
        if (!recorder.isTimeUp() || kickUnderWay) {
            return;
        }
        management.injuries().treatAtTheWhistle(agents);
        if (isFinished()) {
            return;
        }
        tireThePlayers();
        MatchPeriod ending = recorder.period();
        MatchSchedule.Closing closing = ground.schedule().closingOf(ending, recorder.score());
        recorder.endPeriod(closing.event(), closing.next());
        if (ending == MatchPeriod.FIRST_HALF) {
            recoverThePlayers();
        }
    }

    private void tireWhenDue() {
        if (!isFinished() && management.energy().isSettlementDue(step)) {
            tireThePlayers();
            management.injuries().strikeRunners(agents);
        }
    }

    private void tireThePlayers() {
        for (MatchSide side : MatchSide.values()) {
            List<FatigueUpdate.BandShift> shifts = management.energy().settle(agents, side);
            recorder.fatigueShifted(EventType.PLAYER_TIRED, side, shifts);
        }
    }

    private void recoverThePlayers() {
        for (MatchSide side : MatchSide.values()) {
            List<FatigueUpdate.BandShift> shifts = management.energy().recover(agents, side);
            recorder.fatigueShifted(EventType.PLAYER_RECOVERED, side, shifts);
        }
    }
}
