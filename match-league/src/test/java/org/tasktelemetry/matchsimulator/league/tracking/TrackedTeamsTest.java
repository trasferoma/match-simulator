package org.tasktelemetry.matchsimulator.league.tracking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class TrackedTeamsTest {

    @Test
    void duplicatesAndMissingOrBlankNamesAreRefused() {
        assertThatThrownBy(() -> new TrackedTeams(List.of("a2", "a2")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TrackedTeams(List.of("a2", " ")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TrackedTeams(Arrays.asList("a2", null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TrackedTeams(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void addingAddsAtTheEndAndRemovingKeepsTheOrderOfTheOthers() {
        TrackedTeams teams = TrackedTeams.none().with("a2").with("b1").with("a3");

        assertThat(teams.names()).containsExactly("a2", "b1", "a3");
        assertThat(teams.without("b1").names()).containsExactly("a2", "a3");
    }

    @Test
    void addingAPresentNameOrRemovingAnAbsentOneChangesNothing() {
        TrackedTeams teams = new TrackedTeams(new ArrayList<>(List.of("a2", "b1")));

        assertThat(teams.with("a2")).isSameAs(teams);
        assertThat(teams.without("zz")).isSameAs(teams);
    }
}
