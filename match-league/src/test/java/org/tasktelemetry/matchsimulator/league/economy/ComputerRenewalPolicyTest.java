package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class ComputerRenewalPolicyTest {

    private static final EconomyProfile PROFILE = FirstSeasonEconomies.PROFILE;
    private static final String ALPHA = "Alpha";
    private static final String BRAVO = "Bravo";
    private static final String CHARLIE = "Charlie";
    private static final String DELTA = "Delta";
    private static final int ROSTER_SIZE = 18;
    private static final int NEXT_SERIES_RANK = 1;
    private static final int ESTIMATE = PROFILE.renewal().replacementSalaryEstimateThousands();
    private static final int STAYING_SALARY = 100;
    private static final int LOW_SALARY = 50;
    private static final int PLENTY = 1_000_000;
    private static final int OLDEST_RENEWABLE_AGE = PROFILE.renewal().maximumAge();
    private static final int TOO_OLD_AGE = OLDEST_RENEWABLE_AGE + 1;
    private static final PlayerContract STAYING = new PlayerContract(STAYING_SALARY, 3);

    private final PlayerValuer valuer = FirstSeasonEconomies.valuer();
    private final PreferredTermRule termRule = PreferredTermRule.of(PROFILE.term(), valuer);
    private final RenewalDemandCalculator calculator = RenewalDemandCalculator.of(PROFILE.demand(), valuer);
    private League league;
    private final ComputerRenewalPolicy policy = ComputerRenewalPolicy.of(PROFILE, valuer, termRule, calculator,
            PodiumSelector.standard());

    @Test
    void theRosterOfTheTestsHasStrictlyIncreasingValuesAboveTheMinimum() {
        Season season = seasonWithAges(Map.of());
        List<Player> roster = rosterOf(season);

        for (int index = 1; index < roster.size(); index++) {
            assertThat(valuer.valueOf(roster.get(index))).as("player " + (index + 1))
                    .isGreaterThan(valuer.valueOf(roster.get(index - 1)));
        }
        assertThat(valuer.valueOf(roster.get(0))).isGreaterThanOrEqualTo(PROFILE.value().minimumThousands());
        assertThat(valuer.valueOf(roster.get(ROSTER_SIZE - 5))).isGreaterThan(PROFILE.value().minimumThousands());
    }

    @Test
    void anExpiringStarterIsRenewedAtItsRequestAndEverythingElseStaysTheSame() {
        Season season = seasonWithAges(Map.of());
        Player best = playerNumber(season, 18);
        Map<Integer, PlayerContract> contracts = Map.of(18, expiringAtTwiceTheValueOf(best));
        LeagueEconomy before = economyOf(season, PLENTY, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of());

        PlayerContract renewed = contractOf(after, best);
        int request = 2 * valuer.valueOf(best);
        assertThat(renewed.renewal()).contains(new AgreedRenewal(request, termRule.yearsFor(best)));
        assertThat(renewed.salaryThousands()).isEqualTo(request);
        assertThat(renewed.yearsLeft()).isEqualTo(1);
        assertThat(after.accounts()).isEqualTo(before.accounts());
        assertThat(renewedPlayersOf(after, season)).containsExactly(best.name());
        ContractBook withoutTheRenewal = after.contracts().with(idOf(best), contractOf(before, best));
        assertThat(withoutTheRenewal).isEqualTo(before.contracts());
    }

    @Test
    void theWeakAndTheOldAreLeftToGoWhileThirtyThreeYearsOldStillRenews() {
        Season season = seasonWithAges(Map.of(18, OLDEST_RENEWABLE_AGE, 17, TOO_OLD_AGE));
        Map<Integer, PlayerContract> contracts = expiringContracts(season, 18, 17, 16, 5, 4);
        LeagueEconomy before = economyOf(season, PLENTY, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of());

        List<String> renewed = renewedPlayersOf(after, season);
        assertThat(renewed).containsExactly(
                playerNumber(season, 18).name(),
                playerNumber(season, 16).name(),
                playerNumber(season, 5).name());
    }

    @Test
    void withoutMarginEvenTheBestPlayersAreLeftToGo() {
        Season season = seasonWithAges(Map.of());
        Player best = playerNumber(season, 18);
        Player second = playerNumber(season, 17);
        Map<Integer, PlayerContract> contracts = expiringContracts(season, 18, 17);
        int cheapest = 2 * valuer.valueOf(second);
        int available = availableToAdmit(2, cheapest) - 1;
        LeagueEconomy before = economyOf(season, available, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of());

        assertThat(renewedPlayersOf(after, season)).isEmpty();
        assertThat(contractOf(after, best)).isEqualTo(contractOf(before, best));
    }

    @Test
    void aCostlyCandidateOverTheLimitIsSkippedAndACheaperOneThatFollowsIsRenewed() {
        Season season = seasonWithAges(Map.of());
        Player best = playerNumber(season, 18);
        Player second = playerNumber(season, 17);
        Map<Integer, PlayerContract> contracts = expiringContracts(season, 18, 17);
        int cheapest = 2 * valuer.valueOf(second);
        int available = availableToAdmit(2, cheapest);
        LeagueEconomy before = economyOf(season, available, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of());

        assertThat(2 * valuer.valueOf(best)).isGreaterThan(cheapest);
        assertThat(renewedPlayersOf(after, season)).containsExactly(second.name());
    }

    @Test
    void theMoreValuablePlayerIsServedFirstWhenOnlyOneFits() {
        Season season = seasonWithAges(Map.of());
        Player best = playerNumber(season, 18);
        Map<Integer, PlayerContract> contracts = expiringContracts(season, 18, 17);
        int available = availableToAdmit(2, 2 * valuer.valueOf(best));
        LeagueEconomy before = economyOf(season, available, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of());

        assertThat(renewedPlayersOf(after, season)).containsExactly(best.name());
    }

    @Test
    void aClubThatRespectsTheLimitClosesWithANonNegativeBalanceAfterRenewalsAndReplacements() {
        Season season = seasonWithAges(Map.of());
        Map<Integer, PlayerContract> contracts = expiringContracts(season, 18, 17, 16, 15);
        Player best = playerNumber(season, 18);
        Player second = playerNumber(season, 17);
        int available = availableToAdmit(4, 2 * valuer.valueOf(best), 2 * valuer.valueOf(second));
        LeagueEconomy before = economyOf(season, available, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of());

        int incoming = PROFILE.clubs().seriesIncomeOf(NEXT_SERIES_RANK, ClubSize.MEDIUM);
        int balance = after.account(CHARLIE).balanceThousands();
        int payroll = payrollAfterThePassage(after, season, Set.of());
        assertThat(renewedPlayersOf(after, season)).containsExactly(best.name(), second.name());
        assertThat(balance + incoming - payroll).isGreaterThanOrEqualTo(0);
    }

    @Test
    void aRetiredPlayerIsNeverRenewedAndDoesNotTakeASpotAmongTheFourteen() {
        Season season = seasonWithAges(Map.of(18, OLDEST_RENEWABLE_AGE));
        Player retired = playerNumber(season, 18);
        Player enteringTheFourteen = playerNumber(season, 4);
        Map<Integer, PlayerContract> contracts = expiringContracts(season, 18, 4);
        LeagueEconomy before = economyOf(season, PLENTY, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of(retired.name()));

        assertThat(renewedPlayersOf(after, season)).containsExactly(enteringTheFourteen.name());
    }

    @Test
    void aPlayerOutsideTheFourteenIsNotRenewedWhenNobodyRetires() {
        Season season = seasonWithAges(Map.of());
        Map<Integer, PlayerContract> contracts = expiringContracts(season, 4);
        LeagueEconomy before = economyOf(season, PLENTY, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of());

        assertThat(renewedPlayersOf(after, season)).isEmpty();
    }

    @Test
    void aRetiredPlayerDoesNotConsumeTheSpendingLimit() {
        Season season = seasonWithAges(Map.of(18, OLDEST_RENEWABLE_AGE));
        Player retired = playerNumber(season, 18);
        Player other = playerNumber(season, 17);
        Map<Integer, PlayerContract> contracts = expiringContracts(season, 18, 17);
        int available = availableToAdmit(2, 2 * valuer.valueOf(other));
        LeagueEconomy before = economyOf(season, available, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of(retired.name()));

        assertThat(renewedPlayersOf(after, season)).containsExactly(other.name());
    }

    @Test
    void aRetiredPlayerWithYearsLeftAndAHighSalaryDoesNotConsumeTheLimitEither() {
        Season season = seasonWithAges(Map.of());
        Player retired = playerNumber(season, 18);
        Player other = playerNumber(season, 17);
        Map<Integer, PlayerContract> contracts = new LinkedHashMap<>(expiringContracts(season, 17));
        contracts.put(18, new PlayerContract(4000, 3));
        int available = availableToAdmit(2, 2 * valuer.valueOf(other));
        LeagueEconomy before = economyOf(season, available, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of(retired.name()));

        assertThat(renewedPlayersOf(after, season)).containsExactly(other.name());
    }

    @Test
    void theFreeSpotOfARetiredPlayerCountsInTheLimitAtTheEstimateOfTheReplacement() {
        Season season = seasonWithAges(Map.of());
        Player retired = playerNumber(season, 18);
        Player other = playerNumber(season, 17);
        Map<Integer, PlayerContract> contracts = expiringContracts(season, 18, 17);
        int available = availableToAdmit(2, 2 * valuer.valueOf(other)) - 1;
        LeagueEconomy before = economyOf(season, available, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of(retired.name()));

        assertThat(renewedPlayersOf(after, season)).isEmpty();
    }

    @Test
    void anAgreedRenewalIsKeptAndItsSalaryCountsInTheLimit() {
        Season season = seasonWithAges(Map.of());
        Player best = playerNumber(season, 18);
        Player second = playerNumber(season, 17);
        AgreedRenewal agreed = new AgreedRenewal(777, 2);
        Map<Integer, PlayerContract> contracts = new LinkedHashMap<>(expiringContracts(season, 17));
        contracts.put(18, expiringAtTwiceTheValueOf(best).withRenewal(agreed));
        int available = availableToAdmit(1, 2 * valuer.valueOf(second)) + (agreed.salaryThousands() - ESTIMATE);
        LeagueEconomy before = economyOf(season, available, contracts);

        LeagueEconomy after = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of());

        assertThat(contractOf(after, best).renewal()).contains(agreed);
        assertThat(contractOf(after, second).hasRenewal()).isTrue();
    }

    @Test
    void theTeamOfTheUserAndTheContractsNotExpiringAreNotTouched() {
        Season season = seasonWithAges(Map.of());
        LeagueEconomy before = economyOf(season, PLENTY, expiringContracts(season, 18));
        Player userPlayer = rosterOfTeam(season, ALPHA).getFirst();
        ContractBook withExpiringUser = before.contracts().with(league.idOf(ALPHA, userPlayer.name()),
                new PlayerContract(LOW_SALARY, 1));
        LeagueEconomy withUser = before.withContracts(withExpiringUser);

        LeagueEconomy afterUser = policy.renew(withUser, season, ALPHA, NEXT_SERIES_RANK, Set.of());
        LeagueEconomy afterComputer = policy.renew(withUser, season, CHARLIE, NEXT_SERIES_RANK, Set.of());

        assertThat(afterUser).isEqualTo(withUser);
        assertThat(renewedPlayersOf(afterComputer, season)).hasSize(1);
        assertThat(afterComputer.contracts().expiringWithoutRenewal(idsOf(ALPHA))).hasSize(1);
        assertThat(afterComputer.contracts().expiringWithoutRenewal(idsOf(BRAVO))).isEqualTo(
                withUser.contracts().expiringWithoutRenewal(idsOf(BRAVO)));
    }

    @Test
    void aClosedEconomyIsReturnedAsItIs() {
        Season season = seasonWithAges(Map.of());
        LeagueEconomy none = LeagueEconomy.none();

        LeagueEconomy after = policy.renew(none, season, CHARLIE, NEXT_SERIES_RANK, Set.of());

        assertThat(after).isSameAs(none);
    }

    @Test
    void theSameInputGivesTheSameEconomy() {
        Season season = seasonWithAges(Map.of());
        LeagueEconomy before = economyOf(season, PLENTY, expiringContracts(season, 18, 17, 9));

        LeagueEconomy first = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of());
        LeagueEconomy second = policy.renew(before, season, CHARLIE, NEXT_SERIES_RANK, Set.of());

        assertThat(first).isEqualTo(second);
    }

    @Test
    void aNullArgumentIsRefused() {
        Season season = seasonWithAges(Map.of());
        LeagueEconomy economy = economyOf(season, PLENTY, Map.of());

        assertThatNullPointerException()
                .isThrownBy(() -> policy.renew(economy, season, CHARLIE, NEXT_SERIES_RANK, null))
                .withMessageContaining("retired names must not be null");
    }

    private Season seasonWithAges(Map<Integer, Integer> agesByNumber) {
        List<LeagueTeam> teams = List.of(
                TestSquads.team(ALPHA, TeamTier.MEDIUM),
                TestSquads.team(BRAVO, TeamTier.MEDIUM),
                new LeagueTeam(rosterNamed(CHARLIE, agesByNumber), TeamTier.MEDIUM),
                TestSquads.team(DELTA, TeamTier.MEDIUM));
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(ALPHA, BRAVO, CHARLIE, DELTA);
        LeagueGroup group = new LeagueGroup("A", 1, teams, calendar);
        league = new League(21L, List.of(group), ALPHA);
        return SeasonScript.of(league).buildWithEconomy();
    }

    private Squad rosterNamed(String teamName, Map<Integer, Integer> agesByNumber) {
        List<Player> players = new ArrayList<>();
        for (int number = 1; number <= ROSTER_SIZE; number++) {
            int age = agesByNumber.getOrDefault(number, Player.DEFAULT_AGE);
            int level = 45 + 2 * number;
            PlayerAttributes attributes = new PlayerAttributes(level, level, level, level, level, level, level,
                    level, level);
            String name = String.format("%s p%02d", teamName, number);
            players.add(new Player(name, roleOf(number), age, attributes));
        }
        CoachProfile coach = new CoachProfile(teamName + " coach", new CoachAttributes(50));
        return new Squad(teamName, coach, players);
    }

    private Role roleOf(int number) {
        if (number <= 2) {
            return Role.GOALKEEPER;
        }
        if (number <= 8) {
            return Role.DEFENDER;
        }
        return number <= 14 ? Role.MIDFIELDER : Role.FORWARD;
    }

    private List<Player> rosterOf(Season season) {
        return rosterOfTeam(season, CHARLIE);
    }

    private List<Player> rosterOfTeam(Season season, String teamName) {
        return season.league().teamNamed(teamName).squad().players();
    }

    private Player playerNumber(Season season, int number) {
        return rosterOf(season).get(number - 1);
    }

    private PlayerId idOf(Player player) {
        return league.idOf(CHARLIE, player.name());
    }

    private List<PlayerId> idsOf(String teamName) {
        return league.teamNamed(teamName).playerIds();
    }

    private PlayerContract expiringAtTwiceTheValueOf(Player player) {
        return new PlayerContract(2 * valuer.valueOf(player), 1);
    }

    private Map<Integer, PlayerContract> expiringContracts(Season season, int... numbers) {
        Map<Integer, PlayerContract> contracts = new LinkedHashMap<>();
        for (int number : numbers) {
            Player player = playerNumber(season, number);
            contracts.put(number, expiringAtTwiceTheValueOf(player));
        }
        return contracts;
    }

    private LeagueEconomy economyOf(Season season, int availableThousands, Map<Integer, PlayerContract> overrides) {
        LeagueEconomy base = season.economy();
        ContractBook contracts = base.contracts();
        for (int number = 1; number <= ROSTER_SIZE; number++) {
            PlayerContract contract = overrides.getOrDefault(number, STAYING);
            contracts = contracts.with(idOf(playerNumber(season, number)), contract);
        }
        int seriesIncome = PROFILE.clubs().seriesIncomeOf(NEXT_SERIES_RANK, ClubSize.MEDIUM);
        List<FinancialMovement> noMovements = List.of();
        ClubAccount account = new ClubAccount(ClubSize.MEDIUM, availableThousands - seriesIncome, noMovements);
        return base.withContracts(contracts).withAccount(CHARLIE, account);
    }

    private int availableToAdmit(int expiringPlayers, int... renewalCosts) {
        int staying = (ROSTER_SIZE - expiringPlayers) * STAYING_SALARY;
        int freeSlots = expiringPlayers * ESTIMATE;
        int available = staying + freeSlots;
        for (int renewalCost : renewalCosts) {
            available += renewalCost - ESTIMATE;
        }
        return available;
    }

    private PlayerContract contractOf(LeagueEconomy economy, Player player) {
        return economy.contracts().contractOf(idOf(player)).orElseThrow();
    }

    private List<String> renewedPlayersOf(LeagueEconomy economy, Season season) {
        return rosterOf(season).stream()
                .filter(player -> contractOf(economy, player).hasRenewal())
                .sorted((left, right) -> valuer.valueOf(right) - valuer.valueOf(left))
                .map(Player::name)
                .toList();
    }

    private int payrollAfterThePassage(LeagueEconomy economy, Season season, Set<String> retired) {
        int payroll = 0;
        for (Player player : rosterOf(season)) {
            PlayerContract contract = contractOf(economy, player);
            boolean staysAtItsSalary = !contract.isExpiring() && !retired.contains(player.name());
            boolean isRenewed = contract.hasRenewal() && !retired.contains(player.name());
            if (isRenewed) {
                payroll += contract.renewal().orElseThrow().salaryThousands();
            } else if (staysAtItsSalary) {
                payroll += contract.salaryThousands();
            } else {
                payroll += ESTIMATE;
            }
        }
        return payroll;
    }
}
