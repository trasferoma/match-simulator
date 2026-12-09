package org.tasktelemetry.matchsimulator.engine.knockout;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.config.KnockoutConfig;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public final class ShootoutResolver {

    private final KnockoutConfig config;
    private final MatchRandom random;

    public ShootoutResolver(KnockoutConfig config, MatchRandom random) {
        this.config = config;
        this.random = random;
    }

    public double scoringProbability(Player shooter, Player goalkeeper) {
        int shooting = shooter.attributes().shooting();
        int goalkeeping = goalkeeper.attributes().goalkeeping();
        return config.scoringProbabilityOf(shooting, goalkeeping);
    }

    public ShootoutKickOutcome resolveKick(Player shooter, Player goalkeeper) {
        double scoringProbability = scoringProbability(shooter, goalkeeper);
        if (random.occurs(scoringProbability)) {
            return ShootoutKickOutcome.SCORED;
        }
        if (random.occurs(config.offTargetShare())) {
            return ShootoutKickOutcome.OFF_TARGET;
        }
        return ShootoutKickOutcome.SAVED;
    }
}
