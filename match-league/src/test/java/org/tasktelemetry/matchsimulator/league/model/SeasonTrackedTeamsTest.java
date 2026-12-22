package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.tracking.TrackedTeams;

class SeasonTrackedTeamsTest {

    @Test
    void aStartedSeasonTracksNoTeam() {
        Season season = Season.started(league().withUserTeam("a1"));

        assertThat(season.trackedTeams()).isEqualTo(TrackedTeams.none());
    }

    @Test
    void theTrackedTeamsAreReplacedNotMerged() {
        Season season = new Season(league().withUserTeam("a1"));
        season.recordTrackedTeams(new TrackedTeams(List.of("a2", "b1")));

        season.recordTrackedTeams(new TrackedTeams(List.of("b2")));

        assertThat(season.trackedTeams().names()).containsExactly("b2");
    }

    @ParameterizedTest
    @MethodSource("refusedLists")
    void anInvalidListIsRefusedAndLeavesTheSeasonUnchanged(String reason, boolean withUserTeam,
            List<String> names) {
        Season season = new Season(withUserTeam ? league().withUserTeam("a1") : league());
        TrackedTeams requested = new TrackedTeams(names);

        assertThatThrownBy(() -> season.recordTrackedTeams(requested))
                .as(reason)
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.trackedTeams()).isEqualTo(TrackedTeams.none());
    }

    @Test
    void anEmptyListIsAlwaysAccepted() {
        Season withoutUser = new Season(league());

        withoutUser.recordTrackedTeams(TrackedTeams.none());

        assertThat(withoutUser.trackedTeams().isEmpty()).isTrue();
    }

    @Test
    void fiveTrackedTeamsAreAccepted() {
        Season season = new Season(league().withUserTeam("a1"));
        TrackedTeams five = new TrackedTeams(List.of("a2", "a3", "a4", "b1", "b2"));

        season.recordTrackedTeams(five);

        assertThat(season.trackedTeams()).isEqualTo(five);
    }

    private static Stream<Arguments> refusedLists() {
        return Stream.of(
                Arguments.of("sixth team", true, List.of("a2", "a3", "a4", "b1", "b2", "b3")),
                Arguments.of("unknown team", true, List.of("a2", "nowhere")),
                Arguments.of("user team", true, List.of("a2", "a1")),
                Arguments.of("league without user team", false, List.of("a2")));
    }

    private static League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }
}
