package org.tasktelemetry.matchsimulator.league.save;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

record RecordBookDocument(
        @JsonProperty("formatVersion") Integer formatVersion,
        @JsonProperty("records") List<RecordEntry> records) {

    static final int FORMAT_VERSION = 1;

    @JsonCreator
    RecordBookDocument {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record RecordEntry(
            @JsonProperty("kind") String kind,
            @JsonProperty("division") String division,
            @JsonProperty("value") Integer value,
            @JsonProperty("teamName") String teamName,
            @JsonProperty("playerName") String playerName,
            @JsonProperty("seasonNumber") Integer seasonNumber,
            @JsonProperty("runId") String runId,
            @JsonProperty("match") MatchEntry match) {

        @JsonCreator
        RecordEntry {
        }
    }

    record MatchEntry(
            @JsonProperty("opponent") String opponent,
            @JsonProperty("goalsFor") Integer goalsFor,
            @JsonProperty("goalsAgainst") Integer goalsAgainst,
            @JsonProperty("competition") String competition,
            @JsonProperty("atHome") Boolean atHome) {

        @JsonCreator
        MatchEntry {
        }
    }
}
