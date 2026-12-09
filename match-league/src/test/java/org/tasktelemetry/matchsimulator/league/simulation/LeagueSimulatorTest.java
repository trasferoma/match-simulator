package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.model.UserMatchMissingException;

class LeagueSimulatorTest {

    private static final long LEAGUE_SEED = 77L;

    private final LeagueSimulator simulator = LeagueSimulator.standard();

    @Test
    void roundSimulationClosesTheRoundWithAResultForEveryGroup() {
        Season season = new Season(smallLeague());

        simulator.simulateRound(season);

        assertThat(season.closedRoundCount()).isEqualTo(1);
        List<MatchResult> results = season.closedResults().get(0);
        assertThat(results).hasSize(4);
        assertThat(results).extracting(MatchResult::round).containsOnly(1);
        for (LeagueGroup group : season.league().groups()) {
            assertThat(season.resultsOf(group)).hasSize(2);
        }
    }

    @Test
    void aFixtureGivesTheSameResultWhateverTheOrderOfThePlayedMatches() {
        League league = smallLeague();
        List<Fixture> fixtures = new ArrayList<>(fixturesOfRound(league, 1));
        List<MatchResult> forward = simulateAll(league, 1, fixtures);
        Collections.reverse(fixtures);

        List<MatchResult> backward = simulateAll(league, 1, fixtures);

        Collections.reverse(backward);
        assertThat(backward).isEqualTo(forward);
    }

    @Test
    void anIsolatedFixtureGivesTheResultItHasInTheWholeRound() {
        League league = smallLeague();
        Season season = new Season(league);
        simulator.simulateRound(season);
        List<Fixture> fixtures = fixturesOfRound(league, 1);
        Fixture last = fixtures.get(fixtures.size() - 1);

        MatchResult isolated = LeagueSimulator.standard().simulateFixture(league, 1, last);

        List<MatchResult> inRound = season.closedResults().get(0);
        assertThat(inRound.get(inRound.size() - 1)).isEqualTo(isolated);
    }

    @Test
    void theSameFixtureDoesNotAlwaysGiveTheSameScoreInDifferentRounds() {
        League league = smallLeague();
        Fixture fixture = fixturesOfRound(league, 1).get(0);

        long distinctScores = IntStream.rangeClosed(1, 12)
                .mapToObj(round -> simulator.simulateFixture(league, round, fixture))
                .map(result -> result.homeGoals() + "-" + result.awayGoals())
                .distinct()
                .count();

        assertThat(distinctScores).isGreaterThan(1);
    }

    @Test
    void theUserResultIsRegisteredAsGivenAndTheOthersAreSimulated() {
        League league = smallLeague().withUserTeam(firstTeamName(smallLeague()));
        Season season = new Season(league);
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        ExternalMatchResult userResult = new ExternalMatchResult(userFixture.home(), userFixture.away(), 7, 5);

        simulator.playRound(season, userResult);

        assertThat(season.closedRoundCount()).isEqualTo(1);
        List<MatchResult> results = season.closedResults().get(0);
        assertThat(results).hasSize(4);
        MatchResult registered = resultOf(results, userFixture);
        assertThat(registered.homeGoals()).isEqualTo(7);
        assertThat(registered.awayGoals()).isEqualTo(5);
        Fixture other = otherFixture(league, userFixture);
        MatchResult expectedOther = simulator.simulateFixture(league, 1, other);
        assertThat(resultOf(results, other)).isEqualTo(expectedOther);
    }

    @Test
    void anExternalResultThatIsNotTheUserMatchIsRejectedWithoutAnyEffect() {
        League league = smallLeague().withUserTeam(firstTeamName(smallLeague()));
        Season season = new Season(league);
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        Fixture other = otherFixture(league, userFixture);
        ExternalMatchResult notTheUserMatch = new ExternalMatchResult(other.home(), other.away(), 1, 0);

        assertThatIllegalArgumentException().isThrownBy(() -> simulator.playRound(season, notTheUserMatch));

        assertThat(season.closedRoundCount()).isZero();
    }

    @Test
    void anExternalResultWithInvertedTeamsIsRejectedWithoutAnyEffect() {
        League league = smallLeague().withUserTeam(firstTeamName(smallLeague()));
        Season season = new Season(league);
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        ExternalMatchResult inverted = new ExternalMatchResult(userFixture.away(), userFixture.home(), 1, 0);

        assertThatIllegalArgumentException().isThrownBy(() -> simulator.playRound(season, inverted));

        assertThat(season.closedRoundCount()).isZero();
    }

    @Test
    void negativeGoalsInTheExternalResultAreRejectedWithoutAnyEffect() {
        League league = smallLeague().withUserTeam(firstTeamName(smallLeague()));
        Season season = new Season(league);
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        ExternalMatchResult negative = new ExternalMatchResult(userFixture.home(), userFixture.away(), -1, 0);

        assertThatIllegalArgumentException().isThrownBy(() -> simulator.playRound(season, negative));

        assertThat(season.closedRoundCount()).isZero();
    }

    @Test
    void aMissingUserResultIsRejectedWithoutAnyEffect() {
        League league = smallLeague().withUserTeam(firstTeamName(smallLeague()));
        Season season = new Season(league);

        assertThatThrownBy(() -> simulator.playRound(season, null))
                .isInstanceOf(UserMatchMissingException.class);

        assertThat(season.closedRoundCount()).isZero();
    }

    @Test
    void playingARoundWithoutAUserTeamIsRejectedWithoutAnyEffect() {
        Season season = new Season(smallLeague());
        ExternalMatchResult anyResult = new ExternalMatchResult("A", "B", 1, 0);

        assertThatIllegalStateException().isThrownBy(() -> simulator.playRound(season, anyResult));

        assertThat(season.closedRoundCount()).isZero();
    }

    @Test
    void roundSimulationPlaysTheUserMatchToo() {
        League league = smallLeague().withUserTeam(firstTeamName(smallLeague()));
        Season season = new Season(league);
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        MatchResult expected = simulator.simulateFixture(league, 1, userFixture);

        simulator.simulateRound(season);

        assertThat(resultOf(season.closedResults().get(0), userFixture)).isEqualTo(expected);
    }

    @Test
    void simulatingOnAFinishedSeasonIsRejected() {
        Season season = new Season(smallLeague());
        simulator.simulateSeason(season);
        League league = season.league();
        ExternalMatchResult anyResult = new ExternalMatchResult("A", "B", 1, 0);

        assertThatIllegalStateException().isThrownBy(() -> simulator.simulateRound(season));
        assertThatIllegalStateException().isThrownBy(() -> simulator.simulateSeason(season));
        assertThat(season.league()).isEqualTo(league);
        League withUser = league.withUserTeam(firstTeamName(league));
        Season finishedWithUser = new Season(withUser, season.closedResults());
        assertThatIllegalStateException().isThrownBy(() -> simulator.playRound(finishedWithUser, anyResult));
    }

    @Test
    void theIncidentsOfAPlayedFixtureBelongToPlayersOfTheRosterOfTheirTeam() {
        League league = smallLeague();
        Season season = new Season(league);
        Fixture fixture = fixturesOfRound(league, 1).get(0);

        List<TeamIncident> incidents = IntStream.rangeClosed(1, 30)
                .mapToObj(round -> simulator.playFixture(season, round, fixture))
                .flatMap(played -> played.incidents().stream())
                .toList();

        assertThat(incidents).isNotEmpty();
        assertThat(incidents).allSatisfy(incident -> assertBelongsToAFixtureTeam(league, fixture, incident));
    }

    @Test
    void playFixtureRejectsNullArguments() {
        League league = smallLeague();
        Season season = new Season(league);
        Fixture fixture = fixturesOfRound(league, 1).get(0);

        assertThatNullPointerException()
                .isThrownBy(() -> simulator.playFixture(null, 1, fixture))
                .withMessageContaining("season");
        assertThatNullPointerException()
                .isThrownBy(() -> simulator.playFixture(season, 1, null))
                .withMessageContaining("fixture");
    }

    private static void assertBelongsToAFixtureTeam(League league, Fixture fixture, TeamIncident incident) {
        assertThat(incident.teamName()).isIn(fixture.home(), fixture.away());
        assertThat(league.teamNamed(incident.teamName()).squad().players()).contains(incident.incident().player());
    }

    private List<MatchResult> simulateAll(League league, int round, List<Fixture> fixtures) {
        List<MatchResult> results = new ArrayList<>();
        for (Fixture fixture : fixtures) {
            MatchResult result = simulator.simulateFixture(league, round, fixture);
            results.add(result);
        }
        return results;
    }

    private static List<Fixture> fixturesOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .toList();
    }

    private static Fixture otherFixture(League league, Fixture userFixture) {
        return fixturesOfRound(league, 1).stream()
                .filter(fixture -> !fixture.equals(userFixture))
                .findFirst()
                .orElseThrow();
    }

    private static MatchResult resultOf(List<MatchResult> results, Fixture fixture) {
        return results.stream()
                .filter(result -> result.home().equals(fixture.home()) && result.away().equals(fixture.away()))
                .findFirst()
                .orElseThrow();
    }

    private static String firstTeamName(League league) {
        return league.groups().get(0).teams().get(0).name();
    }

    private static League smallLeague() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        DivisionProfile division = new DivisionProfile("A", 2, List.of(medium, weak), 0);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(division), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(profile, LEAGUE_SEED);
    }
}
