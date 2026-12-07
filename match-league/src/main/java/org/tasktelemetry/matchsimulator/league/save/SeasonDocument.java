package org.tasktelemetry.matchsimulator.league.save;

import java.util.List;

import org.tasktelemetry.matchsimulator.league.model.TeamTier;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import tools.jackson.databind.JsonNode;

@JsonInclude(JsonInclude.Include.NON_NULL)
record SeasonDocument(
        @JsonProperty("formatVersion") Integer formatVersion,
        @JsonProperty("seed") Long seed,
        @JsonProperty("userTeam") String userTeam,
        @JsonProperty("groups") List<GroupEntry> groups,
        @JsonProperty("closedRounds") List<ClosedRoundEntry> closedRounds) {

    static final int FORMAT_VERSION = 1;

    @JsonCreator
    SeasonDocument {
    }

    record GroupEntry(
            @JsonProperty("division") String division,
            @JsonProperty("index") Integer index,
            @JsonProperty("teams") List<TeamEntry> teams,
            @JsonProperty("calendar") List<List<FixtureEntry>> calendar) {

        @JsonCreator
        GroupEntry {
        }
    }

    record TeamEntry(
            @JsonProperty("tier") TeamTier tier,
            @JsonProperty("squad") JsonNode squad) {

        @JsonCreator
        TeamEntry {
        }
    }

    record FixtureEntry(
            @JsonProperty("home") String home,
            @JsonProperty("away") String away) {

        @JsonCreator
        FixtureEntry {
        }
    }

    record ClosedRoundEntry(
            @JsonProperty("round") Integer round,
            @JsonProperty("results") List<ResultEntry> results) {

        @JsonCreator
        ClosedRoundEntry {
        }
    }

    record ResultEntry(
            @JsonProperty("home") String home,
            @JsonProperty("away") String away,
            @JsonProperty("homeGoals") Integer homeGoals,
            @JsonProperty("awayGoals") Integer awayGoals) {

        @JsonCreator
        ResultEntry {
        }
    }
}
