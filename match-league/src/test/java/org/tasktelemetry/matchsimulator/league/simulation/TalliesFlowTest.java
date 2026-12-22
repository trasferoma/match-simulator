package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.ToIntFunction;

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
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerTally;

class TalliesFlowTest {

    private static final long LEAGUE_SEED = 77L;

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final Map<String, Integer> goalsOutsideTheRoster = new TreeMap<>();
    private final Map<String, Integer> goalsConcededOutsideTheRoster = new TreeMap<>();

    @Test
    void theGoalsOfThePlayersAddUpToTheGoalsOfTheResultsOfEveryTeam() {
        Season season = new Season(smallLeague());

        playSeasonCountingThoseOutsideTheRoster(season);

        Map<String, Integer> fromTheResults = goalsScoredByTeam(season);
        Map<String, Integer> fromTheLedger = ledgerTotalsByTeam(season, SeasonTally::goals, goalsOutsideTheRoster);
        assertThat(fromTheResults.values()).anyMatch(goals -> goals > 0);
        assertThat(fromTheLedger).isEqualTo(fromTheResults);
    }

    @Test
    void theGoalsConcededByTheGoalkeepersAddUpToTheGoalsScoredByTheOpponents() {
        Season season = new Season(smallLeague());

        playSeasonCountingThoseOutsideTheRoster(season);

        Map<String, Integer> fromTheResults = goalsConcededByTeam(season);
        Map<String, Integer> fromTheLedger = ledgerTotalsByTeam(season, SeasonTally::goalsConceded,
                goalsConcededOutsideTheRoster);
        assertThat(fromTheResults.values()).anyMatch(goals -> goals > 0);
        assertThat(fromTheLedger).isEqualTo(fromTheResults);
    }

    @Test
    void theSameLeagueGivesTheSameLedgerEveryTime() {
        Season first = new Season(smallLeague());
        Season second = new Season(smallLeague());

        simulator.simulateSeason(first);
        LeagueSimulator.standard().simulateSeason(second);

        assertThat(first.tallies().entries()).isNotEmpty();
        assertThat(second.tallies()).isEqualTo(first.tallies());
    }

    @Test
    void withTheUserTeamTheTotalsStillMatchTheResults() {
        League league = smallLeague();
        Season season = new Season(league.withUserTeam(firstTeamName(league)));

        playSeasonCountingThoseOutsideTheRoster(season);

        Map<String, Integer> goalsFromTheLedger = ledgerTotalsByTeam(season, SeasonTally::goals,
                goalsOutsideTheRoster);
        Map<String, Integer> concededFromTheLedger = ledgerTotalsByTeam(season, SeasonTally::goalsConceded,
                goalsConcededOutsideTheRoster);
        assertThat(goalsFromTheLedger).isEqualTo(goalsScoredByTeam(season));
        assertThat(concededFromTheLedger).isEqualTo(goalsConcededByTeam(season));
    }

    @Test
    void theTalliesOfTheUserMatchGivenWithTheResultEnterTheLedgerLikeTheSimulatedOnes() {
        League league = smallLeague();
        League withUser = league.withUserTeam(firstTeamName(league));
        Season played = new Season(withUser);
        Season simulated = new Season(withUser);
        Fixture userFixture = played.userFixtureOfNextRound().orElseThrow();
        SimulatedFixture userMatch = simulator.playFixture(played, 1, userFixture);
        ExternalMatchResult userResult = externalResultOf(userMatch);

        simulator.playRound(played, userResult);
        simulator.simulateRound(simulated);

        assertThat(userResult.tallies()).isEqualTo(userMatch.tallies());
        assertThat(played.tallies()).isEqualTo(simulated.tallies());
    }

    @Test
    void aUserResultWithoutTalliesLeavesTheUserMatchOutOfTheLedgerButClosesTheRound() {
        League league = smallLeague();
        League withUser = league.withUserTeam(firstTeamName(league));
        Season withoutTallies = new Season(withUser);
        Season simulated = new Season(withUser);
        Fixture userFixture = withoutTallies.userFixtureOfNextRound().orElseThrow();
        ExternalMatchResult userResult = new ExternalMatchResult(userFixture.home(), userFixture.away(), 1, 0);

        simulator.playRound(withoutTallies, userResult);
        simulator.simulateRound(simulated);

        assertThat(withoutTallies.closedRoundCount()).isEqualTo(1);
        assertThat(totalMatches(withoutTallies)).isPositive().isLessThan(totalMatches(simulated));
    }

    @Test
    void theCupTurnsDoNotFeedTheLedger() {
        League league = smallLeague();
        Season withoutCup = new Season(league);
        Season withCup = Season.started(league);
        LeagueSimulator withoutMorale = LeagueSimulator.standard(TeamStrengthFactorRule.withoutMorale());

        withoutMorale.simulateSeason(withoutCup);
        withoutMorale.simulateSeason(withCup);

        assertThat(withCup.tallies()).isEqualTo(withoutCup.tallies());
    }

    @Test
    void playFixtureCarriesTheTalliesOfTheSummary() {
        Season season = new Season(smallLeague());
        Fixture fixture = season.league().groups().get(0).calendar().fixturesOf(1).get(0);

        SimulatedFixture simulated = simulator.playFixture(season, 1, fixture);

        assertThat(simulated.tallies().home()).isNotEmpty();
        assertThat(simulated.tallies().away()).isNotEmpty();
    }

    private void playSeasonCountingThoseOutsideTheRoster(Season season) {
        while (!season.isOver()) {
            int round = season.nextRound();
            countThoseOutsideTheRosterOfTheRound(season, round);
            playRound(season, round);
        }
    }

    private void playRound(Season season, int round) {
        Optional<Fixture> userFixture = season.userFixtureOfNextRound();
        if (userFixture.isEmpty()) {
            simulator.simulateRound(season);
            return;
        }
        SimulatedFixture userMatch = simulator.playFixture(season, round, userFixture.get());
        ExternalMatchResult userResult = externalResultOf(userMatch);
        simulator.playRound(season, userResult);
    }

    private void countThoseOutsideTheRosterOfTheRound(Season season, int round) {
        League league = season.league();
        List<Fixture> fixtures = league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .toList();
        for (Fixture fixture : fixtures) {
            SimulatedFixture simulated = simulator.playFixture(season, round, fixture);
            countThoseOutsideTheRoster(league, simulated.tallies().home());
            countThoseOutsideTheRoster(league, simulated.tallies().away());
        }
    }

    private void countThoseOutsideTheRoster(League league, List<PlayerTally> sideTallies) {
        for (PlayerTally tally : sideTallies) {
            if (!isInTheRoster(league, tally)) {
                goalsOutsideTheRoster.merge(tally.teamName(), tally.goals(), Integer::sum);
                goalsConcededOutsideTheRoster.merge(tally.teamName(), tally.goalsConceded(), Integer::sum);
            }
        }
    }

    private boolean isInTheRoster(League league, PlayerTally tally) {
        return league.teamNamed(tally.teamName()).squad().players().stream()
                .anyMatch(player -> player.name().equals(tally.playerName()));
    }

    private Map<String, Integer> ledgerTotalsByTeam(Season season, ToIntFunction<SeasonTally> counter,
            Map<String, Integer> outsideTheRoster) {
        Map<String, Integer> totals = new TreeMap<>(outsideTheRoster);
        for (Map.Entry<PlayerId, SeasonTally> entry : season.tallies().entries().entrySet()) {
            String teamName = season.league().teamNameOf(entry.getKey()).orElseThrow();
            totals.merge(teamName, counter.applyAsInt(entry.getValue()), Integer::sum);
        }
        return totals;
    }

    private Map<String, Integer> goalsScoredByTeam(Season season) {
        Map<String, Integer> totals = new TreeMap<>();
        for (List<MatchResult> round : season.closedResults()) {
            for (MatchResult result : round) {
                totals.merge(result.home(), result.homeGoals(), Integer::sum);
                totals.merge(result.away(), result.awayGoals(), Integer::sum);
            }
        }
        return totals;
    }

    private Map<String, Integer> goalsConcededByTeam(Season season) {
        Map<String, Integer> totals = new TreeMap<>();
        for (List<MatchResult> round : season.closedResults()) {
            for (MatchResult result : round) {
                totals.merge(result.home(), result.awayGoals(), Integer::sum);
                totals.merge(result.away(), result.homeGoals(), Integer::sum);
            }
        }
        return totals;
    }

    private int totalMatches(Season season) {
        return season.tallies().entries().values().stream()
                .mapToInt(SeasonTally::matches)
                .sum();
    }

    private ExternalMatchResult externalResultOf(SimulatedFixture simulated) {
        MatchResult result = simulated.result();
        MatchRatings ratings = simulated.ratings();
        return new ExternalMatchResult(result.home(), result.away(), result.homeGoals(), result.awayGoals(),
                simulated.incidents(), ratings, simulated.tallies());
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
