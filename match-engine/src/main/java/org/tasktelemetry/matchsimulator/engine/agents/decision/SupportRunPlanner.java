package org.tasktelemetry.matchsimulator.engine.agents.decision;

import java.util.LinkedHashMap;
import java.util.Map;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.ball.OffsideLine;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.movement.TransitionTimer;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlan;
import org.tasktelemetry.matchsimulator.engine.config.agents.DecisionConfig;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class SupportRunPlanner {

    private record Run(double aheadX, double asideY, boolean forward, double misjudgement, int until) {
    }

    private final DecisionConfig.Support config;
    private final DecisionContext context;
    private final OffsideLine offsideLine;
    private final TransitionTimer transitions;
    private final PlayerMotion motion;
    private final Map<PitchAgents.Agent, Run> runs = new LinkedHashMap<>();

    public SupportRunPlanner(DecisionConfig.Support config, DecisionContext context, OffsideLine offsideLine,
            TransitionTimer transitions, PlayerMotion motion) {
        this.config = config;
        this.context = context;
        this.offsideLine = offsideLine;
        this.transitions = transitions;
        this.motion = motion;
    }

    public void apply(PitchAgents agents, MatchSide possession, double ballX, int step) {
        double line = offsideLine.depthFor(agents, possession, ballX);
        boolean breaking = transitions.isRunningTheBreak(possession);
        for (PitchAgents.Agent agent : agents.onSide(possession)) {
            if (!agent.isGoalkeeper() && !agent.actsOnBall()) {
                Run run = runOf(agents, agent, step);
                follow(agent, run, line, breaking);
            }
        }
    }

    private Run runOf(PitchAgents agents, PitchAgents.Agent agent, int step) {
        Run current = runs.get(agent);
        if (current != null && current.until() > step) {
            return current;
        }
        Run planned = plan(agents, agent, step);
        runs.put(agent, planned);
        return planned;
    }

    private Run plan(PitchAgents agents, PitchAgents.Agent agent, int step) {
        int until = step + context.random().nextIntInclusive(config.intervalSteps(), 2 * config.intervalSteps());
        double positioning = context.abilities().of(agent).positioning();
        double misjudgement = context.signedDraw() * config.lineMisjudgement()
                * (config.misjudgementBase() - positioning);
        boolean forwardRun = mayRunForward(agent)
                && context.random().occurs(config.forwardRunChance());
        if (forwardRun) {
            return new Run(config.forwardRunDepth(), 0, true, misjudgement, until);
        }
        double bestAhead = 0;
        double bestAside = 0;
        double bestScore = scoreAt(agents, agent, 0, 0);
        for (int candidate = 1; candidate < config.candidates(); candidate++) {
            double ahead = context.signedDraw() * config.radius();
            double aside = context.signedDraw() * config.radius();
            double score = scoreAt(agents, agent, ahead, aside);
            if (score > bestScore) {
                bestScore = score;
                bestAhead = ahead;
                bestAside = aside;
            }
        }
        return new Run(bestAhead, bestAside, false, misjudgement, until);
    }

    private double scoreAt(PitchAgents agents, PitchAgents.Agent agent, double ahead, double aside) {
        double x = agent.targetX() + context.geometry().forward(agent.side(), ahead);
        double y = agent.targetY() + aside;
        double nearestOpponent = context.reader().spaceAt(agents, agent.side(), x, y);
        double space = Math.min(config.opennessCap(), nearestOpponent);
        double positioning = context.abilities().of(agent).positioning();
        return space * (1 + positioning) / 2 + ahead * config.advanceWeight()
                - crowdingAt(agents, agent, x, y) * config.crowdingPenalty();
    }

    private int crowdingAt(PitchAgents agents, PitchAgents.Agent agent, double x, double y) {
        double squaredRadius = config.crowdingRadius() * config.crowdingRadius();
        int crowd = 0;
        for (PitchAgents.Agent mate : agents.onSide(agent.side())) {
            if (mate != agent
                    && PitchGeometry.squaredDistance(mate.x(), mate.y(), x, y) < squaredRadius) {
                crowd++;
            }
        }
        return crowd;
    }

    private void follow(PitchAgents.Agent agent, Run run, double line, boolean breaking) {
        PitchGeometry geometry = context.geometry();
        boolean sprinting = run.forward() || breaking && breaksForward(agent);
        double ahead = breaking && breaksForward(agent) ? config.breakDepth() : run.aheadX();
        double wanted = geometry.depthOf(agent.side(), agent.targetX()) + ahead;
        double onside = Math.min(wanted, line + run.misjudgement());
        double depth = PitchGeometry.clamp(onside, config.depthMargin(), geometry.length() - config.depthMargin());
        double y = PitchGeometry.clamp(agent.targetY() + run.asideY(), config.widthMargin(),
                geometry.width() - config.widthMargin());
        double x = geometry.xAtDepth(agent.side(), depth);
        double speed = agent.targetSpeed();
        if (sprinting) {
            agent.sprint();
            speed = motion.topSpeed(agent) * config.runSpeedShare();
        }
        agent.headTo(x, y, speed);
    }

    private boolean mayRunForward(PitchAgents.Agent agent) {
        GamePlan.Commitment commitment = context.plans().planOf(agent.side()).commitment();
        return switch (commitment.forwardRunners()) {
            case NOBODY -> false;
            case FORWARDS -> agent.sector() == Role.FORWARD;
            case FORWARDS_AND_WIDE_MIDFIELDERS -> breaksForward(agent);
            case FORWARDS_AND_MIDFIELDERS -> agent.sector() == Role.FORWARD || agent.sector() == Role.MIDFIELDER;
        };
    }

    private boolean breaksForward(PitchAgents.Agent agent) {
        boolean wideMidfielder = agent.sector() == Role.MIDFIELDER
                && Math.abs(agent.widthShare()) > config.wideShare();
        return agent.sector() == Role.FORWARD || wideMidfielder;
    }
}
