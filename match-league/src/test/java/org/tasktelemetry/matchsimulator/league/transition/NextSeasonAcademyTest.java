package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.academy.AcademyIntakes;
import org.tasktelemetry.matchsimulator.league.academy.AcademyProfile;
import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.RetirementRule;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

class NextSeasonAcademyTest {

    private static final int CANDIDATES = 5;
    private static final int MAXIMUM_ADMITTED = 2;
    private static final int MINIMUM_AGE = 16;
    private static final int MAXIMUM_AGE = 17;
    private static final int CONTRACT_YEARS = 2;
    private static final int NO_GAP = 0;
    private static final int NO_SPREAD = 0;
    private static final int ADMITS_EVERYONE = 1000;
    private static final int NO_TALENT = 0;

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final AcademyProfile alwaysAdmitting = new AcademyProfile(CANDIDATES, MAXIMUM_ADMITTED, MINIMUM_AGE,
            MAXIMUM_AGE, CONTRACT_YEARS, NO_GAP, NO_SPREAD, ADMITS_EVERYONE, NO_TALENT, NO_TALENT);

    @Test
    void everyTeamWithPlacesReceivesAcademyYoungstersOnEntryContractsAndNewIdsWithoutTransfers() {
        Season season = firstSeasonWithTheMarket();
        simulator.simulateSeason(season);

        SeasonEvolution evolution = starterWithTheAcademy().startNextSeasonWithEvolution(season);

        Season next = evolution.season();
        AcademyIntakes intakes = evolution.academyIntakes();
        assertThat(intakes.count()).isPositive();
        PlayerContract entryContract = new PlayerContract(EconomyProfile.defaults().value().minimumThousands(),
                CONTRACT_YEARS);
        List<String> transferredNames = next.market().lastTransfers().stream()
                .map(Transfer::playerName)
                .toList();
        for (LeagueGroup group : next.league().groups()) {
            for (LeagueTeam team : group.teams()) {
                List<Player> youngsters = intakes.playersOf(team.name());
                assertThat(youngsters).as(team.name()).hasSizeLessThanOrEqualTo(MAXIMUM_ADMITTED);
                assertTheYoungstersAreOnEntryContractsWithNewIds(season, next, team, youngsters, entryContract);
                assertThat(namesOf(youngsters)).doesNotContainAnyElementsOf(transferredNames);
                assertThePayrollIncludesTheYoungsters(next, team, youngsters, entryContract);
            }
        }
    }

    @Test
    void theAcademyYoungstersOfTheUserAreArrivedAndPrecedeTheYoungstersThatFillTheMinimum() {
        Season season = firstSeasonWithTheMarket();
        simulator.simulateSeason(season);

        SeasonEvolution evolution = starterWithTheAcademy().startNextSeasonWithEvolution(season);

        String userTeam = season.league().userTeamName();
        List<String> academyNames = namesOf(evolution.academyIntakes().playersOf(userTeam));
        List<String> arrivedNames = namesOf(evolution.userRoster().orElseThrow().arrived());
        assertThat(arrivedNames).containsAll(academyNames);
        if (!academyNames.isEmpty()) {
            int firstAcademyIndex = arrivedNames.indexOf(academyNames.getFirst());
            int afterAcademyIndex = firstAcademyIndex + academyNames.size();
            assertThat(arrivedNames.subList(firstAcademyIndex, afterAcademyIndex)).isEqualTo(academyNames);
        }
    }

    @Test
    void noTeamExceedsTheRosterMaximumBecauseOfTheAcademy() {
        Season season = firstSeasonWithTheMarket();
        simulator.simulateSeason(season);

        SeasonEvolution evolution = starterWithTheAcademy().startNextSeasonWithEvolution(season);

        int maximumPlayers = MarketProfile.defaults().roster().maximumPlayers();
        for (LeagueGroup group : evolution.season().league().groups()) {
            for (LeagueTeam team : group.teams()) {
                List<Player> youngsters = evolution.academyIntakes().playersOf(team.name());
                if (!youngsters.isEmpty()) {
                    Squad squad = team.squad();
                    assertThat(squad.players()).as(team.name()).hasSizeLessThanOrEqualTo(maximumPlayers);
                }
            }
        }
    }

    @Test
    void aLeagueStartedWithoutTheMarketHasNoAcademyYoungsters() {
        FirstSeasonStarter firstSeasonStarter = FirstSeasonStarter.standardWithoutMarket();
        League league = FinishedSeasons.generatedTwoSeriesLeagueWithUser();
        Season season = firstSeasonStarter.start(league);
        simulator.simulateSeason(season);

        SeasonEvolution evolution = starterWithTheAcademy().startNextSeasonWithEvolution(season);

        assertThat(evolution.academyIntakes().count()).isZero();
    }

    @Test
    void theSameSeedGivesTheSameRostersContractsAndIntakes() {
        SeasonEvolution first = playOneSeasonWithTheAcademy();
        SeasonEvolution second = playOneSeasonWithTheAcademy();

        assertThat(second.season().league()).isEqualTo(first.season().league());
        assertThat(second.season().economy()).isEqualTo(first.season().economy());
        assertThat(second.academyIntakes()).isEqualTo(first.academyIntakes());
    }

    private void assertTheYoungstersAreOnEntryContractsWithNewIds(Season finished, Season next, LeagueTeam team,
            List<Player> youngsters, PlayerContract entryContract) {
        int firstNewId = finished.league().nextPlayerId();
        for (Player youngster : youngsters) {
            assertThat(youngster.age()).isBetween(MINIMUM_AGE, MAXIMUM_AGE);
            PlayerId id = next.league().idOf(team.name(), youngster.name());
            assertThat(id.value()).isGreaterThanOrEqualTo(firstNewId);
            assertThat(next.economy().contracts().contractOf(id)).contains(entryContract);
        }
    }

    private void assertThePayrollIncludesTheYoungsters(Season next, LeagueTeam team, List<Player> youngsters,
            PlayerContract entryContract) {
        List<PlayerId> youngsterIds = youngsters.stream()
                .map(youngster -> next.league().idOf(team.name(), youngster.name()))
                .toList();
        List<PlayerId> otherIds = team.playerIds().stream()
                .filter(id -> !youngsterIds.contains(id))
                .toList();
        int payroll = next.economy().contracts().payrollOf(team.playerIds());
        int payrollWithoutYoungsters = next.economy().contracts().payrollOf(otherIds);
        int youngstersSalaries = youngsters.size() * entryContract.salaryThousands();
        assertThat(payroll).as(team.name()).isEqualTo(payrollWithoutYoungsters + youngstersSalaries);
    }

    private SeasonEvolution playOneSeasonWithTheAcademy() {
        Season season = firstSeasonWithTheMarket();
        simulator.simulateSeason(season);
        return starterWithTheAcademy().startNextSeasonWithEvolution(season);
    }

    private Season firstSeasonWithTheMarket() {
        FirstSeasonStarter firstSeasonStarter = FirstSeasonStarter.standard();
        League league = FinishedSeasons.generatedTwoSeriesLeagueWithUser();
        return firstSeasonStarter.start(league);
    }

    private NextSeasonStarter starterWithTheAcademy() {
        EvolutionProfile evolutionProfile = EvolutionProfile.defaults();
        PlayerEvolver playerEvolver = new PlayerEvolver(evolutionProfile);
        RetirementRule retirementRule = new RetirementRule(evolutionProfile);
        ReplacementPlayerGenerator replacementGenerator = ReplacementPlayerGenerator.standard();
        RosterEvolver rosterEvolver = new RosterEvolver(playerEvolver, retirementRule, replacementGenerator,
                evolutionProfile);
        SeasonEconomyTransition economyTransition = SeasonEconomyTransition.standard(alwaysAdmitting);
        return new NextSeasonStarter(new MovementPlanner(), new CalendarBuilder(), rosterEvolver,
                SeasonArchiver.standard(), economyTransition);
    }

    private static List<String> namesOf(List<Player> players) {
        return players.stream()
                .map(Player::name)
                .toList();
    }
}
