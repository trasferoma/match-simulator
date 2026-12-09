package org.tasktelemetry.matchsimulator.league.evolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;

class SeasonEvolutionTest {

    private static final Squad SQUAD = TestSquads.squad("a1");

    private static Season season() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        return new Season(new League(7L, List.of(group), "a1"));
    }

    @Test
    void anEvolutionWithTheUserRosterExposesItAsOptional() {
        Season season = season();
        RosterEvolution roster = new RosterEvolution("a1", SQUAD, List.of(), List.of(), List.of());

        SeasonEvolution evolution = new SeasonEvolution(season, roster);

        assertThat(evolution.season()).isSameAs(season);
        assertThat(evolution.userRoster()).contains(roster);
    }

    @Test
    void anEvolutionWithoutTheUserRosterHasAnEmptyOptional() {
        Season season = season();

        SeasonEvolution evolution = new SeasonEvolution(season);

        assertThat(evolution.season()).isSameAs(season);
        assertThat(evolution.userRoster()).isEmpty();
    }

    @Test
    void aMissingSeasonIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new SeasonEvolution(null));
        assertThatNullPointerException().isThrownBy(() -> new SeasonEvolution(null, null));
    }
}
