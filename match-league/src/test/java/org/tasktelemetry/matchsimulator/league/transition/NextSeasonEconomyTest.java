package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubFinanceProfile;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.RetirementRule;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

class NextSeasonEconomyTest {

    private static final EconomyProfile PROFILE = EconomyProfile.defaults();
    private static final ClubFinanceProfile CLUBS = PROFILE.clubs();
    private static final int SEASONS = 3;
    private static final int EXAMPLE_SEEDS = 40;
    private static final int OLD_ENOUGH_FOR_THE_DISCOUNT = 33;
    private static final int STAYING_YEARS = 3;
    private static final int STAYING_SALARY = 100;
    private static final String COMPUTER_TEAM = "a2";
    private static final String USER_TEAM = "a4";
    private static final String RETIRED_DEFENDER = "a2 defender";
    private static final String RENEWED_FORWARD = "a2 forward";
    private static final String RENEWED_MIDFIELDER = "a2 midfielder";
    private static final String STAYING_GOALKEEPER = "a2 goalkeeper";

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final NextSeasonStarter starter = NextSeasonStarter.standard();
    private final FirstSeasonStarter firstSeasonStarter = FirstSeasonStarter.standardWithoutMarket();
    private final PlayerValuer valuer = valuerOfTheStandardScale();
    private final PreferredTermRule termRule = PreferredTermRule.of(PROFILE.term(), valuer);
    private final InitialContractGenerator generator = InitialContractGenerator.of(PROFILE, valuer, termRule);

    @Test
    void threeSeasonsKeepEveryRosterTheSameSizeWithAContractPerPlayerAndCoherentBalances() {
        Season season = firstSeasonStarter.start(FinishedSeasons.generatedTwoSeriesLeagueWithUser());

        for (int index = 0; index < SEASONS; index++) {
            simulator.simulateSeason(season);
            Season next = starter.startNextSeason(season);

            assertRostersAndContracts(season, next);
            assertBalancesAreCoherent(season, next);
            assertUserLogEndsWithTheShareAndTheSalaries(next);
            season = next;
        }
    }

    @Test
    void theSameSeedGivesTheSameHistoryOfTheAccounts() {
        List<LeagueEconomy> first = economiesOfThreeSeasons();
        List<LeagueEconomy> second = economiesOfThreeSeasons();

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theReplacementOfAPlayerOfTwentySevenAtSixtyPercentIsPaidLessThanHim() {
        Player leaving = playerAtLevelFraction("Leaving", 0.6, 27);
        Player replacement = playerAtLevelFraction("Replacement", 0.2, 17);

        assertThat(valuer.levelFractionOf(leaving)).isCloseTo(0.6, within(0.03));
        assertThat(valuer.levelFractionOf(replacement)).isCloseTo(0.2, within(0.03));
        assertTheReplacementIsPaidLessOnManySeeds(leaving, replacement);
    }

    @Test
    void theReplacementOfAPlayerOfThirtyThreeAtEightyPercentIsPaidLessThanHim() {
        Player leaving = playerAtLevelFraction("Leaving", 0.8, 33);
        Player replacement = playerAtLevelFraction("Replacement", 0.35, 16);

        assertThat(valuer.levelFractionOf(leaving)).isCloseTo(0.8, within(0.03));
        assertThat(valuer.levelFractionOf(replacement)).isCloseTo(0.35, within(0.03));
        assertTheReplacementIsPaidLessOnManySeeds(leaving, replacement);
    }

    @Test
    void aRenewalAgreedByTheUserBecomesTheContractAndAnExpiringPlayerWithoutRenewalLeaves() {
        League league = FinishedSeasons.twoSeriesLeague(USER_TEAM);
        Season finished = finishedWithEconomy(league);
        PlayerId renewed = league.idOf(USER_TEAM, USER_TEAM + " defender");
        PlayerId leaving = league.idOf(USER_TEAM, USER_TEAM + " midfielder");
        ContractBook book = finished.economy().contracts()
                .with(renewed, new PlayerContract(400, 1, new AgreedRenewal(520, 2)))
                .with(leaving, new PlayerContract(300, 1));
        finished.recordEconomy(finished.economy().withContracts(book));

        Season next = starter.startNextSeason(finished);

        ContractBook nextBook = next.economy().contracts();
        assertThat(nextBook.contractOf(renewed)).contains(new PlayerContract(520, 2));
        assertThat(nextBook.contractOf(leaving)).isEmpty();
        List<Player> nextRoster = next.league().teamNamed(USER_TEAM).squad().players();
        assertThat(nextRoster).extracting(Player::name).doesNotContain(USER_TEAM + " midfielder");
        assertThat(nextRoster).hasSameSizeAs(league.teamNamed(USER_TEAM).squad().players());
    }

    @Test
    void theEvolutionOfTheUserRosterListsTheExpiredPlayerAsReleasedAndNotAsRetired() {
        League league = FinishedSeasons.twoSeriesLeague(USER_TEAM);
        Season finished = finishedWithEconomy(league);
        PlayerId leaving = league.idOf(USER_TEAM, USER_TEAM + " midfielder");
        ContractBook book = finished.economy().contracts().with(leaving, new PlayerContract(300, 1));
        finished.recordEconomy(finished.economy().withContracts(book));

        SeasonEvolution evolution = starter.startNextSeasonWithEvolution(finished);

        RosterEvolution userRoster = evolution.userRoster().orElseThrow();
        assertThat(userRoster.released()).extracting(Player::name).contains(USER_TEAM + " midfielder");
        assertThat(userRoster.retired()).extracting(Player::name).doesNotContain(USER_TEAM + " midfielder");
    }

    @Test
    void aRetiredPlayerIsNotRenewedAndDoesNotConsumeTheSpendingLimitOfTheComputerTeam() {
        RenewalScenario scenario = renewalScenario();
        League finishedLeague = scenario.finished().league();

        Season next = starter.startNextSeason(scenario.finished());

        ContractBook nextBook = next.economy().contracts();
        assertThat(nextBook.contractOf(key(finishedLeague, RETIRED_DEFENDER))).isEmpty();
        assertThat(nextBook.contractOf(key(finishedLeague, RENEWED_FORWARD)))
                .hasValueSatisfying(contract -> assertThat(contract.salaryThousands())
                        .isEqualTo(scenario.forwardSalary()));
        assertThat(nextBook.contractOf(key(finishedLeague, RENEWED_MIDFIELDER)))
                .hasValueSatisfying(contract -> assertThat(contract.salaryThousands())
                        .isEqualTo(scenario.midfielderSalary()));
        assertThat(nextBook.contractOf(key(finishedLeague, STAYING_GOALKEEPER)))
                .contains(new PlayerContract(STAYING_SALARY, STAYING_YEARS - 1));
    }

    @Test
    void theRenewalRuleOfTheComputerReadsTheAgesBeforeTheEvolution() {
        RenewalScenario scenario = renewalScenario();
        Player forwardBefore = playerNamed(scenario.finished(), RENEWED_FORWARD);
        assertThat(forwardBefore.age()).isEqualTo(OLD_ENOUGH_FOR_THE_DISCOUNT);

        Season next = starter.startNextSeason(scenario.finished());

        Player forwardAfter = playerNamed(next, RENEWED_FORWARD);
        assertThat(forwardAfter.age()).isEqualTo(OLD_ENOUGH_FOR_THE_DISCOUNT + 1);
        PlayerId forwardId = key(scenario.finished().league(), RENEWED_FORWARD);
        assertThat(next.economy().contracts().contractOf(forwardId)).isPresent();
    }

    @Test
    void aLeagueWithoutAnOpenEconomyIsEvolvedExactlyAsBeforeAndStaysWithoutEconomy() {
        League league = FinishedSeasons.twoSeriesLeague(USER_TEAM);
        Season finished = FinishedSeasons.withoutCup(league);
        long nextSeed = nextSeedOf(league.seed());

        Season next = starter.startNextSeason(finished);

        RosterEvolver evolver = standardRosterEvolver();
        for (LeagueTeam team : teamsOf(league)) {
            Squad expected = evolver.evolve(team, finished.ratings(), nextSeed).squad();
            assertThat(next.league().teamNamed(team.name()).squad()).isEqualTo(expected);
        }
        assertThat(next.economy().isOpen()).isFalse();
    }

    private List<LeagueEconomy> economiesOfThreeSeasons() {
        List<LeagueEconomy> economies = new ArrayList<>();
        Season season = firstSeasonStarter.start(FinishedSeasons.generatedTwoSeriesLeagueWithUser());
        for (int index = 0; index < SEASONS; index++) {
            simulator.simulateSeason(season);
            season = starter.startNextSeason(season);
            economies.add(season.economy());
        }
        return economies;
    }

    private void assertRostersAndContracts(Season finished, Season season) {
        int players = 0;
        for (LeagueTeam team : teamsOf(season.league())) {
            List<Player> roster = team.squad().players();
            int previousSize = finished.league().teamNamed(team.name()).squad().players().size();
            assertThat(roster).as(team.name()).hasSize(previousSize);
            for (Player player : roster) {
                PlayerId id = team.idOf(player.name());
                PlayerContract contract = season.economy().contracts().contractOf(id).orElseThrow();
                assertThat(contract.yearsLeft()).isBetween(PlayerContract.MIN_YEARS, PlayerContract.MAX_YEARS);
                players++;
            }
        }
        assertThat(season.economy().contracts().entries()).hasSize(players);
    }

    private void assertBalancesAreCoherent(Season finished, Season next) {
        List<String> divisions = divisionsOf(next.league());
        for (LeagueGroup group : next.league().groups()) {
            int seriesRank = divisions.indexOf(group.division()) + 1;
            for (LeagueTeam team : group.teams()) {
                ClubAccount before = finished.economy().account(team.name());
                ClubAccount after = next.economy().account(team.name());
                int income = CLUBS.seriesIncomeOf(seriesRank, before.size());
                int payroll = next.economy().contracts().payrollOf(team.playerIds());
                assertThat(after.size()).as(team.name()).isEqualTo(before.size());
                int cashAfterTheSalaries = before.balanceThousands() + income - payroll;
                int cashCap = Math.max(payroll * 25 / 100, income - payroll);
                assertThat(after.balanceThousands()).as(team.name())
                        .isEqualTo(Math.min(cashAfterTheSalaries, cashCap));
            }
        }
    }

    private void assertUserLogEndsWithTheShareAndTheSalaries(Season next) {
        String userTeam = next.league().userTeamName();
        List<MovementCause> causes = next.economy().account(userTeam).movements().stream()
                .map(FinancialMovement::cause)
                .filter(cause -> cause != MovementCause.OWNER_WITHHOLDING)
                .toList();
        assertThat(causes).endsWith(MovementCause.SERIES_SHARE, MovementCause.SALARIES);
    }

    private void assertTheReplacementIsPaidLessOnManySeeds(Player leaving, Player replacement) {
        for (long seed = 1; seed <= EXAMPLE_SEEDS; seed++) {
            PlayerContract leavingContract = generator.contractOf(leaving, "Team", seed);
            PlayerContract replacementContract = generator.contractOf(replacement, "Team", seed);

            assertThat(replacementContract.salaryThousands()).as("seed " + seed)
                    .isLessThan(leavingContract.salaryThousands());
        }
    }

    private Player playerAtLevelFraction(String name, double fraction, int age) {
        Player closest = playerAtLevel(name, 1, age);
        for (int level = 2; level <= 100; level++) {
            Player candidate = playerAtLevel(name, level, age);
            double candidateGap = Math.abs(valuer.levelFractionOf(candidate) - fraction);
            double closestGap = Math.abs(valuer.levelFractionOf(closest) - fraction);
            if (candidateGap < closestGap) {
                closest = candidate;
            }
        }
        return closest;
    }

    private static Player playerAtLevel(String name, int level, int age) {
        PlayerAttributes attributes = attributesAt(level);
        return new Player(name, Role.MIDFIELDER, age, attributes);
    }

    private static PlayerAttributes attributesAt(int level) {
        return new PlayerAttributes(level, level, level, level, level, level, level, level, level);
    }

    private RenewalScenario renewalScenario() {
        long leagueSeed = leagueSeedWhereOnlyTheDefenderRetires();
        League league = leagueWithThePlayersOfTheComputerTeam(leagueSeed);
        Season finished = finishedWithEconomy(league);
        Player defender = playerNamed(finished, RETIRED_DEFENDER);
        Player forward = playerNamed(finished, RENEWED_FORWARD);
        Player midfielder = playerNamed(finished, RENEWED_MIDFIELDER);
        Player goalkeeper = playerNamed(finished, STAYING_GOALKEEPER);
        int defenderSalary = valuer.valueOf(defender);
        int forwardSalary = valuer.valueOf(forward);
        int midfielderSalary = valuer.valueOf(midfielder);
        assertThat(defenderSalary).isGreaterThan(forwardSalary);
        assertThat(forwardSalary).isGreaterThan(midfielderSalary);
        ContractBook book = finished.economy().contracts()
                .with(key(league, defender.name()), new PlayerContract(defenderSalary, 1))
                .with(key(league, forward.name()), new PlayerContract(forwardSalary, 1))
                .with(key(league, midfielder.name()), new PlayerContract(midfielderSalary, 1))
                .with(key(league, goalkeeper.name()), new PlayerContract(STAYING_SALARY, STAYING_YEARS));
        int estimate = PROFILE.renewal().replacementSalaryEstimateThousands();
        int needed = STAYING_SALARY + estimate + forwardSalary + midfielderSalary;
        ClubAccount previous = finished.economy().account(COMPUTER_TEAM);
        int income = CLUBS.seriesIncomeOf(1, previous.size());
        ClubAccount tight = new ClubAccount(previous.size(), needed - income, List.of());
        LeagueEconomy economy = finished.economy().withContracts(book).withAccount(COMPUTER_TEAM, tight);
        finished.recordEconomy(economy);
        return new RenewalScenario(finished, forwardSalary, midfielderSalary);
    }

    private long leagueSeedWhereOnlyTheDefenderRetires() {
        Squad squad = squadOfTheComputerTeam();
        RosterEvolver evolver = standardRosterEvolver();
        for (long seed = 1; seed <= 5000; seed++) {
            long nextSeed = nextSeedOf(seed);
            Set<String> retired = evolver.retirementsOf(squad, RatingLedger.EMPTY, nextSeed);
            boolean defenderRetires = retired.contains(RETIRED_DEFENDER);
            boolean forwardStays = !retired.contains(RENEWED_FORWARD);
            if (defenderRetires && forwardStays) {
                return seed;
            }
        }
        throw new AssertionError("no seed makes only the defender retire");
    }

    private League leagueWithThePlayersOfTheComputerTeam(long seed) {
        LeagueTeam customTeam = new LeagueTeam(squadOfTheComputerTeam(), TeamTier.MEDIUM);
        List<LeagueTeam> teams = List.of(
                TestSquads.team("a1", TeamTier.MEDIUM),
                customTeam,
                TestSquads.team("a3", TeamTier.MEDIUM),
                TestSquads.team("a4", TeamTier.MEDIUM));
        LeagueGroup upper = new LeagueGroup("A", 1, teams, TestSquads.doubleRoundRobinOfFour("a1", "a2", "a3", "a4"));
        LeagueGroup lower = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(seed, List.of(upper, lower), USER_TEAM);
    }

    private Squad squadOfTheComputerTeam() {
        CoachProfile coach = new CoachProfile(COMPUTER_TEAM + " coach", new CoachAttributes(50));
        List<Player> players = List.of(
                new Player(STAYING_GOALKEEPER, Role.GOALKEEPER, 25, attributesAt(50)),
                new Player(RETIRED_DEFENDER, Role.DEFENDER, OLD_ENOUGH_FOR_THE_DISCOUNT, attributesAt(62)),
                new Player(RENEWED_MIDFIELDER, Role.MIDFIELDER, 25, attributesAt(50)),
                new Player(RENEWED_FORWARD, Role.FORWARD, OLD_ENOUGH_FOR_THE_DISCOUNT, attributesAt(60)));
        return new Squad(COMPUTER_TEAM, coach, players);
    }

    private Season finishedWithEconomy(League league) {
        Season finished = FinishedSeasons.withoutCup(league);
        Season opened = firstSeasonStarter.start(league);
        finished.recordEconomy(opened.economy());
        return finished;
    }

    private Player playerNamed(Season season, String playerName) {
        return teamsOf(season.league()).stream()
                .flatMap(team -> team.squad().players().stream())
                .filter(player -> player.name().equals(playerName))
                .findFirst()
                .orElseThrow();
    }

    private static PlayerId key(League league, String playerName) {
        return league.idOf(COMPUTER_TEAM, playerName);
    }

    private static List<LeagueTeam> teamsOf(League league) {
        return league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .toList();
    }

    private static List<String> divisionsOf(League league) {
        return league.groups().stream()
                .map(LeagueGroup::division)
                .distinct()
                .toList();
    }

    private static long nextSeedOf(long seed) {
        long streamId = SeedMixer.ofText("next season");
        return SeedMixer.mix(seed, streamId);
    }

    private static RosterEvolver standardRosterEvolver() {
        EvolutionProfile profile = EvolutionProfile.defaults();
        return new RosterEvolver(new PlayerEvolver(profile), new RetirementRule(profile),
                ReplacementPlayerGenerator.standard(), profile);
    }

    private static PlayerValuer valuerOfTheStandardScale() {
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        StarScale scale = scaleDeriver.derive(LeagueProfile.defaults());
        return PlayerValuer.of(PROFILE.value(), scale);
    }

    private record RenewalScenario(Season finished, int forwardSalary, int midfielderSalary) {
    }
}
