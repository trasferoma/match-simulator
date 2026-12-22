package org.tasktelemetry.matchsimulator.league.tracking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;

class TeamTrackingDeskTest {

    private final TeamTrackingDesk desk = TeamTrackingDesk.standard();

    @Test
    void trackingKeepsTheOrderAndTrackingAgainRemovesTheTeam() {
        Season season = new Season(league().withUserTeam("a1"));

        desk.toggle(season, "b1");
        desk.toggle(season, "a2");
        desk.toggle(season, "a3");
        desk.toggle(season, "a2");

        assertThat(season.trackedTeams().names()).containsExactly("b1", "a3");
    }

    @Test
    void aFinishedSeasonRefusesToTrack() {
        Season season = finishedSeason();

        assertThatThrownBy(() -> desk.toggle(season, "a2"))
                .isInstanceOf(IllegalStateException.class);

        assertThat(season.trackedTeams().isEmpty()).isTrue();
    }

    private Season finishedSeason() {
        League league = league().withUserTeam("a1");
        List<List<MatchResult>> rounds = IntStream.rangeClosed(1, league.groups().get(0).calendar().roundCount())
                .mapToObj(round -> resultsOfRound(league, round))
                .toList();
        return new Season(league, rounds);
    }

    private List<MatchResult> resultsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> resultOf(round, fixture))
                .toList();
    }

    private MatchResult resultOf(int round, Fixture fixture) {
        return new MatchResult(round, fixture.home(), fixture.away(), 1, 0);
    }

    private League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }
}
