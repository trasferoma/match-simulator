package org.tasktelemetry.matchsimulator.teamfile;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

record TeamFileDocument(
        @JsonProperty("name") String name,
        @JsonProperty("coach") CoachEntry coach,
        @JsonProperty("players") List<PlayerEntry> players) {

    @JsonCreator
    TeamFileDocument {
    }

    record CoachEntry(
            @JsonProperty("name") String name,
            @JsonProperty("attributes") CoachAttributesEntry attributes) {

        @JsonCreator
        CoachEntry {
        }
    }

    record CoachAttributesEntry(@JsonProperty("tacticalReading") Integer tacticalReading) {

        @JsonCreator
        CoachAttributesEntry {
        }
    }

    record PlayerEntry(
            @JsonProperty("name") String name,
            @JsonProperty("role") String role,
            @JsonProperty("age") Integer age,
            @JsonProperty("growth") Integer growth,
            @JsonProperty("resilience") Integer resilience,
            @JsonProperty("attributes") AttributesEntry attributes) {

        @JsonCreator
        PlayerEntry {
        }
    }

    record AttributesEntry(
            @JsonProperty("passing") Integer passing,
            @JsonProperty("dribbling") Integer dribbling,
            @JsonProperty("shooting") Integer shooting,
            @JsonProperty("tackling") Integer tackling,
            @JsonProperty("positioning") Integer positioning,
            @JsonProperty("pace") Integer pace,
            @JsonProperty("aerial") Integer aerial,
            @JsonProperty("goalkeeping") Integer goalkeeping,
            @JsonProperty("stamina") Integer stamina) {

        @JsonCreator
        AttributesEntry {
        }
    }
}
