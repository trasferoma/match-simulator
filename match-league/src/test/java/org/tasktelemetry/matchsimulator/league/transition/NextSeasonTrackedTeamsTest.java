package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.tracking.TrackedTeams;

class NextSeasonTrackedTeamsTest {

    @Test
    void theNextSeasonStartsWithoutTrackedTeamsEvenIfTheFinishedOneHadFive() {
        League league = FinishedSeasons.twoSeriesLeague("a1");
        Season finished = FinishedSeasons.withoutCup(league);
        finished.recordTrackedTeams(new TrackedTeams(List.of("a2", "a3", "a4", "b1", "b2")));

        Season next = NextSeasonStarter.standard().startNextSeason(finished);

        assertThat(next.trackedTeams().isEmpty()).isTrue();
        assertThat(finished.trackedTeams().size()).isEqualTo(5);
    }
}
