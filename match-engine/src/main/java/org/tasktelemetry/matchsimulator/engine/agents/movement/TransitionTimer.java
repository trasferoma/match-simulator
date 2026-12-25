package org.tasktelemetry.matchsimulator.engine.agents.movement;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.GamePlan;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.config.agents.DefenceConfig;

public final class TransitionTimer {

    private final DefenceConfig.Transition config;
    private final double stepSeconds;
    private final SidePlans plans;
    private MatchSide winner;
    private int stepsSinceTurnover;

    public TransitionTimer(DefenceConfig.Transition config, double stepSeconds, SidePlans plans) {
        this.config = Objects.requireNonNull(config, "transition configuration must not be null");
        this.stepSeconds = stepSeconds;
        this.plans = Objects.requireNonNull(plans, "side plans must not be null");
    }

    public void turnover(MatchSide newWinner) {
        winner = Objects.requireNonNull(newWinner, "turnover winner must not be null");
        stepsSinceTurnover = 0;
    }

    public void advance() {
        stepsSinceTurnover++;
    }

    public boolean isBreaking(MatchSide side) {
        return side == winner && elapsedSeconds() < config.breakSeconds();
    }

    public boolean isRunningTheBreak(MatchSide side) {
        if (side != winner) {
            return false;
        }
        GamePlan.Verticality verticality = plans.planOf(side).verticality();
        return elapsedSeconds() < config.breakSeconds() + verticality.breakShiftSeconds();
    }

    public boolean isCounterPressing(MatchSide side) {
        boolean lostTheBall = winner != null && side != winner;
        if (!lostTheBall) {
            return false;
        }
        GamePlan.Pressing pressing = plans.planOf(side).pressing();
        return elapsedSeconds() < config.counterPressSeconds() + pressing.counterPressShiftSeconds();
    }

    private double elapsedSeconds() {
        return stepsSinceTurnover * stepSeconds;
    }
}
