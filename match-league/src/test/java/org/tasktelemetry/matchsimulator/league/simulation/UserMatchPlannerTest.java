package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

class UserMatchPlannerTest {

    private static final long LEAGUE_SEED = 77L;
    private static final int ROUNDS_OF_A_GROUP_OF_FOUR = 6;

    private final UserMatchPlanner planner = UserMatchPlanner.standard();
    private final MatchSeedDeriver seedDeriver = new MatchSeedDeriver();

    @Test
    void theFirstMatchIsTheFixtureOfTheFirstRoundWithTheUserAtHome() {
        League league = league("Rossi");
        Season season = new Season(league);

        Optional<UserMatch> match = planner.nextUserMatch(season);

        assertThat(match).isPresent();
        assertThat(match.get().round()).isEqualTo(1);
        assertThat(match.get().home()).isEqualTo(league.teamNamed("Rossi").squad());
        assertThat(match.get().away()).isEqualTo(league.teamNamed("Verdi").squad());
        assertThat(match.get().userSide()).isEqualTo(MatchSide.HOME);
    }

    @Test
    void theUserSideIsAwayWhenTheCalendarPutsTheUserAway() {
        League league = league("Rossi");
        Season season = new Season(league);
        closeRoundsWithDraws(season, 3);

        UserMatch match = planner.nextUserMatch(season).orElseThrow();

        assertThat(match.round()).isEqualTo(4);
        assertThat(match.home()).isEqualTo(league.teamNamed("Verdi").squad());
        assertThat(match.away()).isEqualTo(league.teamNamed("Rossi").squad());
        assertThat(match.userSide()).isEqualTo(MatchSide.AWAY);
    }

    @Test
    void theSeedIsTheOneDerivedFromTheLeagueSeedTheRoundAndTheFixture() {
        League league = league("Rossi");
        Season season = new Season(league);
        closeRoundsWithDraws(season, 3);

        UserMatch match = planner.nextUserMatch(season).orElseThrow();

        long expected = seedDeriver.seedOf(LEAGUE_SEED, 4, new Fixture("Verdi", "Rossi"));
        assertThat(match.seed()).isEqualTo(expected);
    }

    @Test
    void theSameSeasonGivesTheSameMatchEveryTime() {
        Season season = new Season(league("Rossi"));

        UserMatch first = planner.nextUserMatch(season).orElseThrow();
        UserMatch second = planner.nextUserMatch(season).orElseThrow();
        UserMatch fromAnotherPlanner = UserMatchPlanner.standard().nextUserMatch(season).orElseThrow();

        assertThat(second).isEqualTo(first);
        assertThat(fromAnotherPlanner).isEqualTo(first);
    }

    @Test
    void aClosedRoundMovesTheMatchToTheNextRoundWithAnotherSeed() {
        Season season = new Season(league("Rossi"));
        UserMatch first = planner.nextUserMatch(season).orElseThrow();
        closeRoundsWithDraws(season, 1);

        UserMatch second = planner.nextUserMatch(season).orElseThrow();

        assertThat(second.round()).isEqualTo(2);
        assertThat(second.seed()).isNotEqualTo(first.seed());
    }

    @Test
    void thereIsNoMatchWhenTheSeasonIsOver() {
        Season season = new Season(league("Rossi"));
        closeRoundsWithDraws(season, ROUNDS_OF_A_GROUP_OF_FOUR);

        assertThat(planner.nextUserMatch(season)).isEmpty();
    }

    @Test
    void thereIsNoMatchWhenTheLeagueHasNoUserTeam() {
        Season season = new Season(league(null));

        assertThat(planner.nextUserMatch(season)).isEmpty();
    }

    @Test
    void planningDoesNotChangeTheSeason() {
        Season season = new Season(league("Rossi"));
        closeRoundsWithDraws(season, 2);
        List<List<MatchResult>> before = season.closedResults();

        planner.nextUserMatch(season);

        assertThat(season.closedResults()).isEqualTo(before);
        assertThat(season.closedRoundCount()).isEqualTo(2);
        assertThat(season.nextRound()).isEqualTo(3);
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException().isThrownBy(() -> planner.nextUserMatch(null));
        assertThatNullPointerException().isThrownBy(() -> new UserMatchPlanner(null));
    }

    private static League league(String userTeamName) {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, "Rossi", "Verdi", "Blu", "Gialli");
        return new League(LEAGUE_SEED, List.of(group), userTeamName);
    }

    private static void closeRoundsWithDraws(Season season, int roundCount) {
        for (int closed = 0; closed < roundCount; closed++) {
            closeNextRoundWithDraws(season);
        }
    }

    private static void closeNextRoundWithDraws(Season season) {
        int round = season.nextRound();
        List<MatchResult> results = season.league().groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
        season.closeRound(results);
    }
}
