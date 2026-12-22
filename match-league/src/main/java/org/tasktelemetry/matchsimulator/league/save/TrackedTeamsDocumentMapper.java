package org.tasktelemetry.matchsimulator.league.save;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.tracking.TrackedTeams;

final class TrackedTeamsDocumentMapper {

    static final String TRACKED_TEAMS_FIELD = "trackedTeams";

    private final SaveFileErrors errors;

    TrackedTeamsDocumentMapper(SaveFileErrors errors) {
        this.errors = Objects.requireNonNull(errors, "save file errors must not be null");
    }

    List<String> toEntries(Season season) {
        TrackedTeams trackedTeams = season.trackedTeams();
        if (trackedTeams.isEmpty()) {
            return null;
        }
        return trackedTeams.names();
    }

    void restore(SeasonDocument document, Season season) {
        List<String> names = document.trackedTeams();
        if (document.formatVersion() < SeasonDocument.FIRST_VERSION_WITH_TRACKED_TEAMS || names == null) {
            return;
        }
        try {
            TrackedTeams trackedTeams = new TrackedTeams(names);
            season.recordTrackedTeams(trackedTeams);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(TRACKED_TEAMS_FIELD, exception);
        }
    }
}
