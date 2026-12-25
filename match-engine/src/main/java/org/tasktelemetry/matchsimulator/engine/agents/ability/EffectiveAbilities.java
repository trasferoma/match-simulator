package org.tasktelemetry.matchsimulator.engine.agents.ability;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.resolution.OutOfPositionPenalty;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;

public record EffectiveAbilities(PlayerAttributes base, double factor, double paceFactor) {

    public EffectiveAbilities {
        Objects.requireNonNull(base, "base attributes must not be null");
        if (factor <= 0) {
            throw new IllegalArgumentException("ability factor must be positive, was " + factor);
        }
        if (paceFactor <= 0) {
            throw new IllegalArgumentException("pace factor must be positive, was " + paceFactor);
        }
    }

    public EffectiveAbilities(PlayerAttributes base, double factor) {
        this(base, factor, 1);
    }

    public static EffectiveAbilities of(Player player, TeamOnPitch team, double venueFactor,
            OutOfPositionPenalty outOfPosition) {
        double roleFactor = outOfPosition.factorOf(team, player);
        double factor = team.team().strengthFactor() * venueFactor * roleFactor;
        return new EffectiveAbilities(player.attributes(), factor);
    }

    public EffectiveAbilities tiredTo(double freshness) {
        return new EffectiveAbilities(base, factor * freshness, paceFactor * freshness);
    }

    public double passing() {
        return shareOf(base.passing());
    }

    public double dribbling() {
        return shareOf(base.dribbling());
    }

    public double shooting() {
        return shareOf(base.shooting());
    }

    public double tackling() {
        return shareOf(base.tackling());
    }

    public double positioning() {
        return shareOf(base.positioning());
    }

    public double aerial() {
        return shareOf(base.aerial());
    }

    public double goalkeeping() {
        return shareOf(base.goalkeeping());
    }

    public double paceRating() {
        return base.pace() * paceFactor;
    }

    private double shareOf(int rating) {
        return rating * factor / PlayerAttributes.MAX_VALUE;
    }
}
