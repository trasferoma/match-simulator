package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamStrengthFactorRule;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;

class RoundRatingsTest {

    private static final long LEAGUE_SEED = 77L;

    private final LeagueSimulator simulator = LeagueSimulator.standard();

    @Test
    void aSimulatedRoundRegistersThePerformancesOfEveryMatchOfTheRound() {
        Season season = new Season(smallLeague());
        int teamsInTheLeague = season.league().groups().stream()
                .mapToInt(group -> group.teamNames().size())
                .sum();

        simulator.simulateRound(season);

        Map<PlayerId, SeasonPerformance> entries = season.ratings().entries();
        assertThat(entries).isNotEmpty();
        long teamsWithRatings = entries.keySet().stream()
                .map(id -> season.league().teamNameOf(id).orElseThrow())
                .distinct()
                .count();
        assertThat(teamsWithRatings).isEqualTo(teamsInTheLeague);
    }

    @Test
    void aWholeSeasonGivesEveryPlayerOfTheLedgerAtLeastOneMatch() {
        Season season = new Season(smallLeague());

        simulator.simulateSeason(season);

        Map<PlayerId, SeasonPerformance> entries = season.ratings().entries();
        assertThat(entries).isNotEmpty();
        assertThat(entries.values()).allSatisfy(performance -> assertThat(performance.matches()).isPositive());
    }

    @Test
    void theLedgerOfTheSameLeagueIsTheSameEveryTime() {
        Season first = new Season(smallLeague());
        Season second = new Season(smallLeague());

        simulator.simulateSeason(first);
        LeagueSimulator.standard().simulateSeason(second);

        assertThat(second.ratings().entries()).isEqualTo(first.ratings().entries());
    }

    @Test
    void playFixtureCarriesTheRatingsOfTheSummary() {
        Season season = new Season(smallLeague());
        Fixture fixture = season.league().groups().get(0).calendar().fixturesOf(1).get(0);

        SimulatedFixture simulated = simulator.playFixture(season, 1, fixture);

        assertThat(simulated.ratings().home()).isNotEmpty();
        assertThat(simulated.ratings().away()).isNotEmpty();
    }

    @Test
    void theRatingsOfTheUserMatchGivenWithTheResultEnterTheLedgerLikeTheSimulatedOnes() {
        League league = smallLeague();
        League withUser = league.withUserTeam(firstTeamName(league));
        Season played = new Season(withUser);
        Season simulated = new Season(withUser);
        Fixture userFixture = played.userFixtureOfNextRound().orElseThrow();
        SimulatedFixture userMatch = simulator.playFixture(played, 1, userFixture);
        ExternalMatchResult userResult = externalResultOf(userMatch);

        simulator.playRound(played, userResult);
        simulator.simulateRound(simulated);

        assertThat(played.ratings().entries()).isEqualTo(simulated.ratings().entries());
        assertThat(played.closedResults()).isEqualTo(simulated.closedResults());
    }

    @Test
    void aUserResultWithoutRatingsLeavesTheUserMatchOutOfTheLedger() {
        League league = smallLeague();
        League withUser = league.withUserTeam(firstTeamName(league));
        Season season = new Season(withUser);
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        ExternalMatchResult userResult = new ExternalMatchResult(userFixture.home(), userFixture.away(), 1, 0);

        simulator.playRound(season, userResult);

        Map<PlayerId, SeasonPerformance> entries = season.ratings().entries();
        boolean userTeamHasRatings = entries.keySet().stream()
                .map(id -> withUser.teamNameOf(id).orElseThrow())
                .anyMatch(teamName -> teamName.equals(userFixture.home())
                        || teamName.equals(userFixture.away()));
        assertThat(userTeamHasRatings).isFalse();
        assertThat(entries).isNotEmpty();
    }

    @Test
    void theCupTurnsDoNotFeedTheLedger() {
        League league = smallLeague();
        Season withoutCup = new Season(league);
        Season withCup = Season.started(league);
        LeagueSimulator withoutMorale = LeagueSimulator.standard(TeamStrengthFactorRule.withoutMorale());

        withoutMorale.simulateSeason(withoutCup);
        withoutMorale.simulateSeason(withCup);

        assertThat(withCup.ratings().entries()).isEqualTo(withoutCup.ratings().entries());
    }

    private ExternalMatchResult externalResultOf(SimulatedFixture simulated) {
        MatchResult result = simulated.result();
        MatchRatings ratings = simulated.ratings();
        return new ExternalMatchResult(result.home(), result.away(), result.homeGoals(), result.awayGoals(),
                simulated.incidents(), ratings);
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
