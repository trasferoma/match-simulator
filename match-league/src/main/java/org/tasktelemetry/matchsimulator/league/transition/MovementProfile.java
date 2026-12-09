package org.tasktelemetry.matchsimulator.league.transition;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public record MovementProfile(int promotedPerBoundary, TeamTier tierOfPromoted, TeamTier tierOfRelegated) {

    private static final int DEFAULT_PROMOTED_PER_BOUNDARY = 2;
    private static final TeamTier DEFAULT_TIER_OF_PROMOTED = TeamTier.WEAK;
    private static final TeamTier DEFAULT_TIER_OF_RELEGATED = TeamTier.STRONG;

    public MovementProfile {
        Objects.requireNonNull(tierOfPromoted, "tier of promoted teams must not be null");
        Objects.requireNonNull(tierOfRelegated, "tier of relegated teams must not be null");
    }

    public static MovementProfile defaults() {
        int promotedPerBoundary = DEFAULT_PROMOTED_PER_BOUNDARY;
        TeamTier tierOfPromoted = DEFAULT_TIER_OF_PROMOTED;
        TeamTier tierOfRelegated = DEFAULT_TIER_OF_RELEGATED;
        return new MovementProfile(promotedPerBoundary, tierOfPromoted, tierOfRelegated);
    }
}
