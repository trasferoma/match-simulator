package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

class SeasonTransitionCycleTest {

    private static final int SEASONS = 3;
    private static final int TEAMS_PER_GROUP = 4;

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final NextSeasonStarter starter = NextSeasonStarter.standard();
    private final SeasonReviewer reviewer = SeasonReviewer.standard();

    @Test
    void everyNewLeagueIsValidAndEverySeasonCloses() {
        League league = FinishedSeasons.generatedTwoSeriesLeagueWithUser();
        Season season = Season.started(league);

        for (int played = 1; played <= SEASONS; played++) {
            simulator.simulateSeason(season);

            assertThat(season.isOver()).isTrue();
            assertThat(season.cup().isComplete()).isTrue();
            assertThat(reviewer.review(season).userTeamName()).isEqualTo(league.userTeamName());
            season = starter.startNextSeason(season);
            assertTheLeagueKeepsItsShape(season.league(), league);
        }
    }

    @Test
    void everyRosterKeepsItsSizeAndRolesAndTheSeasonNumberGrowsAtEachPassage() {
        League league = FinishedSeasons.generatedTwoSeriesLeagueWithUser();
        Season season = Season.started(league);

        for (int played = 1; played <= SEASONS; played++) {
            simulator.simulateSeason(season);
            Map<String, List<Role>> rolesBefore = rolesByTeam(season.league());

            Season next = starter.startNextSeason(season);

            assertThat(rolesByTeam(next.league())).isEqualTo(rolesBefore);
            assertThat(next.seasonNumber()).isEqualTo(played + 1);
            assertThat(next.ratings().entries()).isEmpty();
            season = next;
        }
    }

    @Test
    void everySeasonHasItsOwnSeed() {
        List<Long> seeds = playSeasons().stream()
                .map(PlayedSeason::seed)
                .toList();

        assertThat(seeds).doesNotHaveDuplicates();
    }

    @Test
    void theSameStartingSeedGivesTheSameSeasons() {
        List<PlayedSeason> first = playSeasons();
        List<PlayedSeason> second = playSeasons();

        assertThat(second).isEqualTo(first);
    }

    private Map<String, List<Role>> rolesByTeam(League league) {
        Map<String, List<Role>> roles = new TreeMap<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                roles.put(team.name(), rolesOf(team.squad()));
            }
        }
        return roles;
    }

    private List<Role> rolesOf(Squad squad) {
        return squad.players().stream()
                .map(Player::role)
                .toList();
    }

    private void assertTheLeagueKeepsItsShape(League next, League start) {
        assertThat(next.groups()).extracting(LeagueGroup::division).containsExactly("A", "B");
        assertThat(next.groups()).allSatisfy(group -> assertThat(group.teams()).hasSize(TEAMS_PER_GROUP));
        assertThat(next.userTeamName()).isEqualTo(start.userTeamName());
    }

    private List<PlayedSeason> playSeasons() {
        League league = FinishedSeasons.generatedTwoSeriesLeagueWithUser();
        Season season = Season.started(league);
        List<PlayedSeason> played = new ArrayList<>();
        for (int count = 1; count <= SEASONS; count++) {
            simulator.simulateSeason(season);
            PlayedSeason summary = new PlayedSeason(season.league().seed(), season.closedResults(),
                    season.cup().winner().orElseThrow());
            played.add(summary);
            season = starter.startNextSeason(season);
        }
        return played;
    }

    private record PlayedSeason(long seed, List<List<MatchResult>> results, String cupWinner) {
    }
}
