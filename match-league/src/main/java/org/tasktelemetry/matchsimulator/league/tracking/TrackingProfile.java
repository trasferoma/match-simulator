package org.tasktelemetry.matchsimulator.league.tracking;

public record TrackingProfile(int maxTeams) {

    private static final int DEFAULT_MAX_TEAMS = 5;

    public TrackingProfile {
        if (maxTeams < 1) {
            throw new IllegalArgumentException("max tracked teams must be at least 1, found " + maxTeams);
        }
    }

    public static TrackingProfile defaults() {
        return new TrackingProfile(DEFAULT_MAX_TEAMS);
    }
}
