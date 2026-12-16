package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;

class NextSeasonPlayerIdsTest {

    private static final String VETERAN_TEAM = "a4";

    private final NextSeasonStarter starter = NextSeasonStarter.standard();

    @Test
    void thoseWhoStayKeepTheirIdAndTheReplacementsTakeTheNextOnesOfTheCounter() {
        League league = FinishedSeasons.twoSeriesLeagueWithVeterans(VETERAN_TEAM, VETERAN_TEAM);
        Season finished = FinishedSeasons.withoutCup(league);

        SeasonEvolution evolution = starter.startNextSeasonWithEvolution(finished);

        League next = evolution.season().league();
        RosterEvolution userRoster = evolution.userRoster().orElseThrow();
        List<String> arrivedNames = namesOf(userRoster.arrived());
        assertThat(arrivedNames).hasSize(4);
        List<PlayerId> arrivedIds = arrivedNames.stream()
                .map(name -> next.idOf(VETERAN_TEAM, name))
                .toList();
        assertThat(arrivedIds).containsExactly(PlayerId.of(33), PlayerId.of(34), PlayerId.of(35), PlayerId.of(36));
        assertThat(next.nextPlayerId()).isEqualTo(37);
        for (LeagueTeam team : teamsOf(next)) {
            if (!team.name().equals(VETERAN_TEAM)) {
                assertThat(team.playerIds()).isEqualTo(league.teamNamed(team.name()).playerIds());
            }
        }
    }

    @Test
    void aRetiredPlayersIdIsNeverGivenAgainOverThreeSeasons() {
        League first = FinishedSeasons.twoSeriesLeagueWithVeterans(VETERAN_TEAM, VETERAN_TEAM);
        List<PlayerId> retiredIds = first.teamNamed(VETERAN_TEAM).playerIds();

        League second = nextLeagueOf(first);
        League third = nextLeagueOf(second);

        assertThat(allIdsOf(second)).doesNotContainAnyElementsOf(retiredIds);
        assertThat(allIdsOf(third)).doesNotContainAnyElementsOf(retiredIds);
        assertThat(allIdsOf(third)).doesNotHaveDuplicates();
        assertThat(second.nextPlayerId()).isGreaterThan(first.nextPlayerId());
        assertThat(third.nextPlayerId()).isGreaterThanOrEqualTo(second.nextPlayerId());
        assertThat(allIdsOf(third)).allMatch(id -> id.value() < third.nextPlayerId());
    }

    @Test
    void theIdsOfTheSurvivorsFollowThemFromSeasonToSeason() {
        League first = FinishedSeasons.twoSeriesLeagueWithVeterans(VETERAN_TEAM, VETERAN_TEAM);
        PlayerId goalkeeperOfA1 = first.idOf("a1", "a1 goalkeeper");

        League second = nextLeagueOf(first);
        League third = nextLeagueOf(second);

        assertThat(second.idOf("a1", "a1 goalkeeper")).isEqualTo(goalkeeperOfA1);
        assertThat(third.idOf("a1", "a1 goalkeeper")).isEqualTo(goalkeeperOfA1);
    }

    @Test
    void aGeneratedLeagueKeepsDistinctIdsBelowTheCounterAndTheRosterMatchesTheEvolution() {
        League league = FinishedSeasons.generatedTwoSeriesLeagueWithUser();
        Season finished = FinishedSeasons.withoutCup(league);

        SeasonEvolution evolution = starter.startNextSeasonWithEvolution(finished);

        League next = evolution.season().league();
        RosterEvolution userRoster = evolution.userRoster().orElseThrow();
        String userTeam = league.userTeamName();
        assertThat(next.teamNamed(userTeam).squad()).isEqualTo(userRoster.squad());
        assertThat(allIdsOf(next)).doesNotHaveDuplicates();
        assertThat(allIdsOf(next)).allMatch(id -> id.value() < next.nextPlayerId());
        assertThat(next.nextPlayerId()).isGreaterThanOrEqualTo(league.nextPlayerId());
    }

    private League nextLeagueOf(League league) {
        Season finished = FinishedSeasons.withoutCup(league);
        Season next = starter.startNextSeason(finished);
        return next.league();
    }

    private static List<String> namesOf(List<Player> players) {
        return players.stream()
                .map(Player::name)
                .toList();
    }

    private static List<LeagueTeam> teamsOf(League league) {
        List<LeagueTeam> teams = new ArrayList<>();
        league.groups().forEach(group -> teams.addAll(group.teams()));
        return teams;
    }

    private static List<PlayerId> allIdsOf(League league) {
        return teamsOf(league).stream()
                .flatMap(team -> team.playerIds().stream())
                .toList();
    }
}
