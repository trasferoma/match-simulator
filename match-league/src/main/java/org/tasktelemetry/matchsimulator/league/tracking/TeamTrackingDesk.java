package org.tasktelemetry.matchsimulator.league.tracking;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Season;

public final class TeamTrackingDesk {

    private TeamTrackingDesk() {
    }

    public static TeamTrackingDesk standard() {
        return new TeamTrackingDesk();
    }

    public void toggle(Season season, String teamName) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        requireTrackingAllowed(season);
        TrackedTeams current = season.trackedTeams();
        TrackedTeams updated = current.contains(teamName) ? current.without(teamName) : current.with(teamName);
        season.recordTrackedTeams(updated);
    }

    private void requireTrackingAllowed(Season season) {
        if (!season.canTrackTeams()) {
            throw new IllegalStateException("teams cannot be tracked: the season has no user team or is over");
        }
    }
}
