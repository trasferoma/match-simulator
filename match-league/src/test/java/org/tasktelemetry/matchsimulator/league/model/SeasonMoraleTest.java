package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;

class SeasonMoraleTest {

    @Test
    void aStartedSeasonHasEveryTeamAtTheOpeningMorale() {
        Season season = Season.started(league());

        assertThat(season.morale()).isEqualTo(LeagueMorale.neutral());
        assertThat(season.morale().moraleOf("a1")).isEqualTo(TeamMorale.opening());
    }

    @Test
    void theNextSeasonStartsFromTheOpeningMoraleWhateverTheOneBefore() {
        League league = league();
        Season season = Season.started(league);
        season.recordMorale(LeagueMorale.neutral().with("a1", new TeamMorale(900, 4, 0)));

        Season next = Season.started(league, 2);

        assertThat(next.morale().moraleOf("a1")).isEqualTo(TeamMorale.opening());
    }

    @Test
    void aRecordedMoraleIsReturned() {
        Season season = Season.started(league());
        LeagueMorale morale = LeagueMorale.neutral().with("b2", new TeamMorale(582, 0, 2));

        season.recordMorale(morale);

        assertThat(season.morale()).isEqualTo(morale);
    }

    @Test
    void aMoraleOfATeamOutsideTheLeagueIsRejected() {
        Season season = Season.started(league());
        LeagueMorale foreign = LeagueMorale.neutral().with("stranger", new TeamMorale(582, 0, 0));

        assertThatThrownBy(() -> season.recordMorale(foreign))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("stranger");
        assertThat(season.morale()).isEqualTo(LeagueMorale.neutral());
    }

    private League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }
}
