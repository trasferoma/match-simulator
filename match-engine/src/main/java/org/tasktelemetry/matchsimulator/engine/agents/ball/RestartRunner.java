package org.tasktelemetry.matchsimulator.engine.agents.ball;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.event.PhaseTracker;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.rules.CelebrationDirector;
import org.tasktelemetry.matchsimulator.engine.agents.rules.RestartPlacer;
import org.tasktelemetry.matchsimulator.engine.agents.rules.RestartTakerPicker;
import org.tasktelemetry.matchsimulator.engine.config.agents.RestartConfig;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public final class RestartRunner {

    public record Staff(RestartTakerPicker takers, RestartPlacer placer, CelebrationDirector celebrations) {
    }

    private final PitchGeometry geometry;
    private final RestartConfig config;
    private final RestartTakerPicker takers;
    private final RestartPlacer placer;
    private final CelebrationDirector celebrations;
    private final BallInPlay ball;
    private final PhaseTracker phases;
    private OutOfPlayRule.Restart pending;
    private PitchAgents.Agent taker;
    private List<PitchAgents.Agent> comingShort = List.of();
    private int waitedSteps;

    public RestartRunner(PitchGeometry geometry, RestartConfig config, Staff staff, BallInPlay ball,
            PhaseTracker phases) {
        this.geometry = geometry;
        this.config = config;
        this.takers = staff.takers();
        this.placer = staff.placer();
        this.celebrations = staff.celebrations();
        this.ball = ball;
        this.phases = phases;
    }

    public void lineUpForKickOff(PitchAgents agents, MatchSide kickingOff) {
        double centreX = geometry.centreX();
        double centreY = geometry.centreY();
        ball.stop(centreX, centreY, kickingOff);
        OutOfPlayRule.Restart kickOff = new OutOfPlayRule.Restart(OutOfPlayRule.RestartKind.KICK_OFF, kickingOff,
                centreX, centreY);
        prepare(agents, kickOff);
        for (PitchAgents.Agent agent : agents.all()) {
            agent.placeAt(agent.targetX(), agent.targetY());
        }
    }

    public void award(PitchAgents agents, OutOfPlayRule.Restart restart) {
        double x = PitchGeometry.clamp(ball.x(), 0, geometry.length());
        double y = PitchGeometry.clamp(ball.y(), 0, geometry.width());
        ball.stop(x, y, restart.side());
        prepare(agents, restart);
    }

    public void awardAfterGoal(PitchAgents agents, OutOfPlayRule.Restart restart, PitchAgents.Agent scorer,
            Score score) {
        award(agents, restart);
        celebrate(agents, scorer, score);
    }

    public void reorganise(PitchAgents agents) {
        if (isPending()) {
            taker = takers.takerFor(agents, pending);
            comingShort = placer.place(agents, pending, taker);
            celebrations.direct();
        }
    }

    public boolean isPending() {
        return pending != null;
    }

    public boolean isPenaltyPending() {
        return isPending() && pending.kind() == OutOfPlayRule.RestartKind.PENALTY;
    }

    public void await(PitchAgents agents) {
        ball.stop(pending.x(), pending.y(), pending.side());
        waitedSteps++;
        if (celebrations.elapse()) {
            reorganise(agents);
            return;
        }
        celebrations.direct();
    }

    public void abandon() {
        pending = null;
        celebrations.stop();
    }

    public boolean isCelebrating(PitchAgents.Agent agent) {
        return celebrations.isCelebrating(agent);
    }

    public PitchAgents.Agent taker() {
        return taker;
    }

    public List<PitchAgents.Agent> comingShort() {
        return comingShort;
    }

    public boolean isReady(PitchAgents agents) {
        RestartConfig.Wait wait = waitFor(pending.kind());
        if (waitedSteps < wait.minimumSteps()) {
            return false;
        }
        double distance = PitchGeometry.distance(taker.x(), taker.y(), pending.x(), pending.y());
        boolean takerThere = distance <= config.movement().takingDistance();
        return takerThere && (waitedSteps >= wait.maximumSteps() || haveAllArrived(agents));
    }

    public OutOfPlayRule.RestartKind complete() {
        OutOfPlayRule.RestartKind kind = pending.kind();
        pending = null;
        celebrations.stop();
        return kind;
    }

    private void celebrate(PitchAgents agents, PitchAgents.Agent scorer, Score score) {
        celebrations.start(agents, scorer, score);
        celebrations.direct();
    }

    private void prepare(PitchAgents agents, OutOfPlayRule.Restart restart) {
        phases.restartAwarded();
        pending = restart;
        waitedSteps = 0;
        celebrations.stop();
        reorganise(agents);
    }

    private boolean haveAllArrived(PitchAgents agents) {
        double reach = config.movement().arrivalDistance();
        for (PitchAgents.Agent agent : agents.all()) {
            double squared = PitchGeometry.squaredDistance(agent.x(), agent.y(), agent.targetX(), agent.targetY());
            if (squared > reach * reach) {
                return false;
            }
        }
        return true;
    }

    private RestartConfig.Wait waitFor(OutOfPlayRule.RestartKind kind) {
        RestartConfig.Waits waits = config.waits();
        return switch (kind) {
            case KICK_OFF -> waits.kickOff();
            case KICK_OFF_AFTER_GOAL -> waits.afterGoal();
            case THROW_IN -> waits.throwIn();
            case GOAL_KICK -> waits.goalKick();
            case CORNER -> waits.corner();
            case FREE_KICK, OFFSIDE_FREE_KICK -> waits.freeKick();
            case PENALTY -> waits.penalty();
        };
    }
}
