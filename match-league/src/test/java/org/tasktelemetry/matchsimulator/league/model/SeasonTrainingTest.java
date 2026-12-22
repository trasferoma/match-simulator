package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingStatus;

class SeasonTrainingTest {

    private final TrainingProfile profile = TrainingProfile.defaults();

    @Test
    void aStartedSeasonHasAFreeTraining() {
        Season season = Season.started(league().withUserTeam("a1"));

        assertThat(season.training()).isEqualTo(TrainingStatus.free());
    }

    @Test
    void aChoiceCanBeMadeOnlyWithUserTeamAFreeStatusAndASeasonStillRunning() {
        Season withoutUser = new Season(league());
        Season free = new Season(league().withUserTeam("a1"));
        Season choosing = new Season(league().withUserTeam("a1"));
        choosing.recordTraining(TrainingStatus.free().choosing(TrainingChoice.REST, profile));
        Season pausing = new Season(league().withUserTeam("a1"));
        pausing.recordTraining(TrainingStatus.free().choosing(TrainingChoice.REST, profile).afterUserMatch());
        Season finished = finishedSeason();

        assertThat(free.canChooseTraining()).isTrue();
        assertThat(withoutUser.canChooseTraining()).isFalse();
        assertThat(choosing.canChooseTraining()).isFalse();
        assertThat(pausing.canChooseTraining()).isFalse();
        assertThat(finished.canChooseTraining()).isFalse();
    }

    @Test
    void recordingATrainingIsRejectedWithoutUserTeam() {
        Season season = new Season(league());
        TrainingStatus chosen = TrainingStatus.free().choosing(TrainingChoice.REST, profile);

        assertThatThrownBy(() -> season.recordTraining(chosen))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no user team");

        assertThat(season.training()).isEqualTo(TrainingStatus.free());
    }

    private Season finishedSeason() {
        League league = league().withUserTeam("a1");
        Season season = new Season(league);
        for (int round = 1; round <= league.roundCount(); round++) {
            season.closeRound(resultsOfRound(league, round));
        }
        return season;
    }

    private League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }

    private List<MatchResult> resultsOfRound(League league, int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(round)) {
                results.add(new MatchResult(round, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }
}
