package org.tasktelemetry.matchsimulator.league.generation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public record TierBand(TeamTier tier, int count, int weakestStrength, int strongestStrength) {

    public TierBand {
        Objects.requireNonNull(tier, "band tier must not be null");
        requireAtLeastOneTeam(tier, count);
        requireOrderedStrengths(tier, weakestStrength, strongestStrength);
    }

    public int strengthOf(int teamIndex) {
        if (count == 1) {
            return (weakestStrength + strongestStrength + 1) / 2;
        }
        int span = strongestStrength - weakestStrength;
        int steps = count - 1;
        int scaledNumerator = 2 * teamIndex * span + steps;
        int increment = scaledNumerator / (2 * steps);
        return weakestStrength + increment;
    }

    private static void requireAtLeastOneTeam(TeamTier tier, int count) {
        if (count < 1) {
            throw new IllegalArgumentException("band " + tier + " needs at least one team, was " + count);
        }
    }

    private static void requireOrderedStrengths(TeamTier tier, int weakestStrength, int strongestStrength) {
        if (weakestStrength > strongestStrength) {
            throw new IllegalArgumentException("band " + tier + " has weakest strength " + weakestStrength
                    + " above strongest strength " + strongestStrength);
        }
    }
}
