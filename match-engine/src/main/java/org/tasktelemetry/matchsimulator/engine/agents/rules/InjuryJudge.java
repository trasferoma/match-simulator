package org.tasktelemetry.matchsimulator.engine.agents.rules;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.agents.decision.DecisionContext;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlan;
import org.tasktelemetry.matchsimulator.engine.config.InjuryConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.InjuryRiskConfig;
import org.tasktelemetry.matchsimulator.engine.event.FoulSeverity;
import org.tasktelemetry.matchsimulator.engine.state.TeamEnergy;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;

public final class InjuryJudge {

    private final InjuryRiskConfig config;
    private final InjuryConfig fouls;
    private final DecisionContext context;
    private final double stepSeconds;

    public InjuryJudge(InjuryRiskConfig config, InjuryConfig fouls, DecisionContext context, double stepSeconds) {
        this.config = Objects.requireNonNull(config, "injury risk configuration must not be null");
        this.fouls = Objects.requireNonNull(fouls, "foul injury configuration must not be null");
        this.context = Objects.requireNonNull(context, "decision context must not be null");
        this.stepSeconds = stepSeconds;
    }

    public void run(PitchAgents.Agent agent) {
        double velocityX = agent.velocityX();
        double velocityY = agent.velocityY();
        double speed = Math.sqrt(velocityX * velocityX + velocityY * velocityY);
        if (speed >= config.runningSpeed()) {
            agent.ran(stepSeconds);
        }
    }

    public boolean isHurtRunning(PitchAgents.Agent agent) {
        double seconds = agent.takeRunningSeconds();
        double risk = runningRisk(agent, seconds);
        return context.random().occurs(risk);
    }

    public boolean isHurtInChallenge(PitchAgents.Agent agent) {
        double risk = challengeRisk(agent);
        return context.random().occurs(risk);
    }

    public boolean isHurtByFoul(PitchAgents.Agent victim, FoulSeverity severity) {
        double risk = foulRisk(victim, severity);
        return context.random().occurs(risk);
    }

    public double runningRisk(PitchAgents.Agent agent, double runningSeconds) {
        double frailty = frailtyOf(agent);
        return atMostCertain(config.perRunningSecond() * runningSeconds * frailty);
    }

    public double challengeRisk(PitchAgents.Agent agent) {
        double frailty = frailtyOf(agent);
        return atMostCertain(config.perChallenge() * frailty);
    }

    public double foulRisk(PitchAgents.Agent victim, FoulSeverity severity) {
        double base = fouls.foulInjuryProbability().get(severity);
        double frailty = frailtyOf(victim);
        return atMostCertain(base * frailty);
    }

    private double frailtyOf(PitchAgents.Agent agent) {
        GamePlan plan = context.plans().planOf(agent.side());
        TeamOnPitch team = context.plans().teamOf(agent.side());
        double energy = team.energy().energyOf(agent.player());
        double missingShare = 1 - energy / TeamEnergy.FULL;
        return plan.exertion().injuryRisk() * (1 + config.tirednessSlope() * missingShare);
    }

    private static double atMostCertain(double risk) {
        return Math.min(1, risk);
    }
}
