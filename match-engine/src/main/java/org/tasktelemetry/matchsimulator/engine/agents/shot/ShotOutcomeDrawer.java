package org.tasktelemetry.matchsimulator.engine.agents.shot;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.config.ShotConfig;

public final class ShotOutcomeDrawer {

    public enum Result {
        GOAL,
        SAVED,
        OFF_TARGET,
        BLOCKED
    }

    private final ShotConfig config;
    private final MatchRandom random;

    public ShotOutcomeDrawer(ShotConfig config, MatchRandom random) {
        this.config = config;
        this.random = random;
    }

    public Result draw(double goalProbability) {
        double goalDraw = random.nextDouble();
        double missDraw = random.nextDouble();
        return resultOf(goalProbability, goalDraw, missDraw);
    }

    public Result drawPenalty(double goalProbability) {
        double goalDraw = random.nextDouble();
        double missDraw = random.nextDouble();
        if (goalDraw < goalProbability) {
            return Result.GOAL;
        }
        double offTargetAmongUnblocked = config.offTargetShare() / (1 - config.blockedShare());
        return missDraw < offTargetAmongUnblocked ? Result.OFF_TARGET : Result.SAVED;
    }

    public Result resultOf(double goalProbability, double goalDraw, double missDraw) {
        if (goalDraw < goalProbability) {
            return Result.GOAL;
        }
        if (missDraw < config.blockedShare()) {
            return Result.BLOCKED;
        }
        if (missDraw < config.blockedShare() + config.offTargetShare()) {
            return Result.OFF_TARGET;
        }
        return Result.SAVED;
    }
}
