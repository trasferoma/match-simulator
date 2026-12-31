package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.RetirementRule;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolver;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;

class NextSeasonEconomyBuilderTest {

    private static final EconomyProfile PROFILE = FirstSeasonEconomies.PROFILE;
    private static final String USER_TEAM = EconomySeasons.ALPHA;
    private static final String RETIRING_TEAM = EconomySeasons.BRAVO;
    private static final String PROMOTED_TEAM = EconomySeasons.ECHO;
    private static final long LEAGUE_SEED = 21L;
    private static final long NEXT_SEED = 99L;
    private static final int UPPER_SERIES = 1;
    private static final int LOWER_SERIES = 2;
    private static final int RICH_BALANCE = 100_000;
    private static final int PRICE = 100;

    private static final League LEAGUE = EconomySeasons.twoSeries(USER_TEAM);
    private static final String EXPIRING_NAME = USER_TEAM + " goalkeeper";
    private static final String RETIRING_NAME = RETIRING_TEAM + " goalkeeper";
    private static final PlayerId EXPIRING = idOf(USER_TEAM, "goalkeeper");
    private static final PlayerId RENEWED = idOf(USER_TEAM, "defender");
    private static final PlayerId TWO_YEARS = idOf(USER_TEAM, "midfielder");
    private static final PlayerId THREE_YEARS = idOf(USER_TEAM, "forward");
    private static final PlayerId RETIRING = idOf(RETIRING_TEAM, "goalkeeper");

    private final NextSeasonEconomyBuilder builder = NextSeasonEconomyBuilder.of(PROFILE,
            FirstSeasonEconomies.generator());
    private final ClubFinanceProfile clubs = PROFILE.clubs();
    private final PlayerValuer valuer = FirstSeasonEconomies.valuer();

    @Test
    void thePlayersWhoLeaveLoseTheirContractWithoutPenaltiesAndTheNewcomersGetOne() {
        Scenario scenario = scenario();

        LeagueEconomy next = scenario.nextEconomy();

        assertThat(next.contracts().contractOf(EXPIRING)).isEmpty();
        assertThat(next.contracts().contractOf(RETIRING)).isEmpty();
        assertThat(next.contracts().entries().keySet()).containsExactlyInAnyOrderElementsOf(scenario.rosterIds());
        for (Player newcomer : scenario.newcomers()) {
            assertThat(next.contracts().contractOf(scenario.idInNextLeague(newcomer.name()))).isPresent();
        }
    }

    @Test
    void aNewcomerGetsAContractFromItsOwnValueWithTheInitialRules() {
        Scenario scenario = scenario();
        LeagueEconomy next = scenario.nextEconomy();
        int variationPercent = PROFILE.term().initialSalaryVariationPercent();

        for (RosterEvolution roster : scenario.rosters().values()) {
            for (Player newcomer : roster.arrived()) {
                PlayerId newcomerId = scenario.nextLeague().idOf(roster.teamName(), newcomer.name());
                PlayerContract contract = next.contracts().contractOf(newcomerId).orElseThrow();
                long value = valuer.valueOf(newcomer);
                long lowest = Math.round(value * (100 - variationPercent) / 100.0);
                long highest = Math.round(value * (100 + variationPercent) / 100.0);
                assertThat((long) contract.salaryThousands()).isBetween(Math.max(1, lowest - 1), highest + 1);
                assertThat(contract.yearsLeft()).isBetween(PlayerContract.MIN_YEARS, PlayerContract.MAX_YEARS);
                assertThat(contract.renewal()).isEmpty();
            }
        }
    }

    @Test
    void aContractWithMoreThanOneYearLosesOneAndKeepsItsSalary() {
        LeagueEconomy next = scenario().nextEconomy();

        assertThat(next.contracts().contractOf(TWO_YEARS)).contains(new PlayerContract(200, 1));
        assertThat(next.contracts().contractOf(THREE_YEARS)).contains(new PlayerContract(150, 2));
    }

    @Test
    void anAgreedRenewalBecomesTheContractWithItsSalaryAndItsTerm() {
        LeagueEconomy next = scenario().nextEconomy();

        assertThat(next.contracts().contractOf(RENEWED)).contains(new PlayerContract(500, 2));
    }

    @Test
    void theBalanceIsCarriedOverThenTheSeriesShareIsCreditedAndTheNewSalariesArePaid() {
        Scenario scenario = scenario();
        LeagueEconomy next = scenario.nextEconomy();

        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(scenario.league())) {
            ClubAccount before = scenario.economy().account(team.name());
            int seriesRank = scenario.seriesRanks().get(team.name());
            int income = clubs.seriesIncomeOf(seriesRank, before.size());
            int payroll = next.contracts().payrollOf(scenario.nextLeague().teamNamed(team.name()).playerIds());
            int cashAfterTheSalaries = before.balanceThousands() + income - payroll;
            assertThat(next.account(team.name()).balanceThousands())
                    .as(team.name())
                    .isEqualTo(Math.min(cashAfterTheSalaries, capOf(payroll, income)));
        }
    }

    @Test
    void theShareFollowsTheNewSeriesButTheSizeOfTheClubDoesNotChange() {
        Scenario scenario = scenario();
        LeagueEconomy next = scenario.nextEconomy();

        ClubAccount before = scenario.economy().account(PROMOTED_TEAM);
        ClubAccount after = next.account(PROMOTED_TEAM);
        int incomeOfTheUpperSeries = clubs.seriesIncomeOf(UPPER_SERIES, before.size());
        int payroll = next.contracts().payrollOf(scenario.nextLeague().teamNamed(PROMOTED_TEAM).playerIds());
        assertThat(after.size()).isEqualTo(before.size());
        int cashAfterTheSalaries = before.balanceThousands() + incomeOfTheUpperSeries - payroll;
        assertThat(after.balanceThousands())
                .isEqualTo(Math.min(cashAfterTheSalaries, capOf(payroll, incomeOfTheUpperSeries)));
    }

    @Test
    void theOwnerTakesOnlyTheOldSavingsAndNeverTheShareOfTheNewSeason() {
        int oldSavings = 4_309;
        Scenario scenario = scenario().withAccount(USER_TEAM, oldSavings, List.of());

        ClubAccount after = scenario.nextEconomy().account(USER_TEAM);

        int shareLeft = scenario.incomeOf(USER_TEAM) - scenario.newSalariesOf(USER_TEAM);
        assertThat(after.balanceThousands()).isEqualTo(shareLeft);
        assertThat(after.movements().getLast().cause()).isEqualTo(MovementCause.OWNER_WITHHOLDING);
        assertThat(after.movements().getLast().amountThousands()).isEqualTo(-oldSavings);
    }

    @Test
    void withSalariesAboveTheShareTheClubStillKeepsAQuarterOfThem() {
        Scenario scenario = scenario()
                .withContract(THREE_YEARS, new PlayerContract(200_000, 3))
                .withAccount(USER_TEAM, 500_000, List.of());

        ClubAccount after = scenario.nextEconomy().account(USER_TEAM);

        assertThat(after.balanceThousands()).isEqualTo(quarterOf(scenario.newSalariesOf(USER_TEAM)));
    }

    @Test
    void theLogOfARichUserTeamGainsTheShareTheSalariesAndTheWithholdingAndTheOtherClubsHaveNoLog() {
        FinancialMovement budget = new FinancialMovement(MovementCause.OPENING_BUDGET, RICH_BALANCE, RICH_BALANCE,
                0, List.of());
        Scenario scenario = scenario().withAccount(USER_TEAM, RICH_BALANCE, List.of(budget));
        LeagueEconomy next = scenario.nextEconomy();

        ClubAccount user = next.account(USER_TEAM);
        List<FinancialMovement> movements = user.movements();
        int payroll = next.contracts().payrollOf(scenario.nextLeague().teamNamed(USER_TEAM).playerIds());
        assertThat(movements).extracting(FinancialMovement::cause)
                .containsExactly(MovementCause.OPENING_BUDGET, MovementCause.SERIES_SHARE, MovementCause.SALARIES,
                        MovementCause.OWNER_WITHHOLDING);
        assertThat(movements.get(2).amountThousands()).isEqualTo(-payroll);
        assertThat(movements.get(3).balanceAfterThousands()).isEqualTo(user.balanceThousands());
        assertThat(next.account(RETIRING_TEAM).movements()).isEmpty();
        assertThat(next.account(PROMOTED_TEAM).movements()).isEmpty();
    }

    @Test
    void theSameInputGivesTheSameEconomy() {
        Scenario scenario = scenario();

        LeagueEconomy first = scenario.nextEconomy();
        LeagueEconomy second = scenario.nextEconomy();

        assertThat(second).isEqualTo(first);
    }

    @Test
    void buildingInTwoStepsGivesTheSameEconomyAsBuildingInOne() {
        Scenario scenario = scenario();

        LeagueEconomy beforeSalaries = scenario.economyBeforeSalaries();
        LeagueEconomy paid = builder.paySalaries(beforeSalaries, scenario.nextLeague());

        assertThat(paid).isEqualTo(scenario.nextEconomy());
    }

    @Test
    void theStepBeforeTheSalariesCreditsTheShareAndPaysNoSalary() {
        Scenario scenario = scenario();

        LeagueEconomy beforeSalaries = scenario.economyBeforeSalaries();

        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(scenario.league())) {
            ClubAccount before = scenario.economy().account(team.name());
            int seriesRank = scenario.seriesRanks().get(team.name());
            int income = clubs.seriesIncomeOf(seriesRank, before.size());
            int payroll = beforeSalaries.contracts()
                    .payrollOf(scenario.nextLeague().teamNamed(team.name()).playerIds());
            int cashAfterTheShare = before.balanceThousands() + income;
            boolean isUserTeam = team.name().equals(USER_TEAM);
            int expected = isUserTeam ? cashAfterTheShare
                    : Math.min(cashAfterTheShare, payroll + capOf(payroll, income));
            assertThat(beforeSalaries.account(team.name()).balanceThousands())
                    .as(team.name())
                    .isEqualTo(expected);
        }
        assertThat(beforeSalaries.contracts()).isEqualTo(scenario.nextEconomy().contracts());
    }

    @Test
    void anOpeningPurchaseOfARichComputerClubComesOutOfTheCapThatItKeeps() {
        Scenario scenario = scenario();
        int cap = scenario.capOfTheNewSalariesOf(RETIRING_TEAM);
        Scenario rich = scenario.withAccount(RETIRING_TEAM, RICH_BALANCE, List.of());
        LeagueEconomy beforeTheMarket = rich.economyBeforeSalaries();
        ClubAccount buyer = beforeTheMarket.account(RETIRING_TEAM);
        FinancialMovement purchase = new FinancialMovement(MovementCause.TRANSFER_PURCHASE, -PRICE,
                buyer.balanceThousands() - PRICE, 0, List.of());
        ClubAccount afterThePurchase = buyer.withMovement(purchase, clubs.keptMovements());

        LeagueEconomy paid = builder.paySalaries(beforeTheMarket.withAccount(RETIRING_TEAM, afterThePurchase),
                rich.nextLeague());

        assertThat(paid.account(RETIRING_TEAM).balanceThousands()).isEqualTo(cap - PRICE);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -100_000})
    void aCashUpToTheCapOrNegativeAfterTheSalariesIsLeftWithoutAnyWithholding(int distanceFromTheCap) {
        Scenario scenario = scenario();
        int cashLeft = scenario.capOfTheNewSalariesOf(USER_TEAM) + distanceFromTheCap;
        int balance = scenario.balanceThatLeaves(USER_TEAM, cashLeft);
        Scenario changed = scenario.withAccount(USER_TEAM, balance, List.of());

        ClubAccount after = changed.nextEconomy().account(USER_TEAM);

        assertThat(after.movements()).extracting(FinancialMovement::cause)
                .containsExactly(MovementCause.SERIES_SHARE, MovementCause.SALARIES);
        assertThat(after.balanceThousands()).isEqualTo(cashLeft);
    }

    @Test
    void thePaymentOfTheSalariesDeductsThePayrollOfTheCurrentRosterOfEveryClub() {
        Scenario scenario = scenario();
        LeagueEconomy beforeSalaries = scenario.economyBeforeSalaries();

        LeagueEconomy paid = builder.paySalaries(beforeSalaries, scenario.nextLeague());

        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(scenario.league())) {
            List<PlayerId> playerIds = scenario.nextLeague().teamNamed(team.name()).playerIds();
            int payroll = beforeSalaries.contracts().payrollOf(playerIds);
            int cashAfterTheSalaries = beforeSalaries.account(team.name()).balanceThousands() - payroll;
            int income = scenario.incomeOf(team.name());
            assertThat(paid.account(team.name()).balanceThousands())
                    .as(team.name())
                    .isEqualTo(Math.min(cashAfterTheSalaries, capOf(payroll, income)));
        }
        assertThat(paid.contracts()).isEqualTo(beforeSalaries.contracts());
    }

    @Test
    void theNewcomersOfATeamGetTheContractTheBuildingWouldHaveGivenThem() {
        Scenario scenario = scenario();
        LeagueEconomy full = scenario.nextEconomy();
        RosterEvolution roster = scenario.rosters().values().stream()
                .filter(candidate -> !candidate.arrived().isEmpty())
                .findFirst()
                .orElseThrow();

        LeagueEconomy withContracts = builder.withContractsOfTheNewcomers(scenario.economyBeforeSalaries(),
                scenario.nextLeague(), roster.teamName(), roster.arrived(), NEXT_SEED);

        for (Player newcomer : roster.arrived()) {
            PlayerId id = scenario.nextLeague().idOf(roster.teamName(), newcomer.name());
            assertThat(withContracts.contracts().contractOf(id)).isEqualTo(full.contracts().contractOf(id));
        }
    }

    @Test
    void theNewcomersWithAnEntryContractGetItAndTheOtherContractsStayTheSame() {
        Scenario scenario = scenario();
        LeagueEconomy before = scenario.economyBeforeSalaries();
        RosterEvolution roster = scenario.rosters().values().stream()
                .filter(candidate -> !candidate.arrived().isEmpty())
                .findFirst()
                .orElseThrow();
        Set<PlayerId> newcomerIds = new LinkedHashSet<>();
        for (Player newcomer : roster.arrived()) {
            newcomerIds.add(scenario.nextLeague().idOf(roster.teamName(), newcomer.name()));
        }
        PlayerContract entryContract = FirstSeasonEconomies.generator().entryContractOf(2);

        LeagueEconomy with = builder.withEntryContractsOfTheNewcomers(before, scenario.nextLeague(),
                roster.teamName(), roster.arrived(), 2);

        for (PlayerId id : newcomerIds) {
            assertThat(with.contracts().contractOf(id)).contains(entryContract);
        }
        for (PlayerId id : scenario.nextLeague().teamNamed(roster.teamName()).playerIds()) {
            if (!newcomerIds.contains(id)) {
                assertThat(with.contracts().contractOf(id)).isEqualTo(before.contracts().contractOf(id));
            }
        }
        assertThat(with.accounts()).isEqualTo(before.accounts());
    }

    @Test
    void thePaymentOfTheSalariesOfAnEconomyThatIsNotOpenBuildsNothing() {
        Scenario scenario = scenario();

        LeagueEconomy paid = builder.paySalaries(LeagueEconomy.none(), scenario.nextLeague());

        assertThat(paid).isEqualTo(LeagueEconomy.none());
    }

    @Test
    void missingPartsOfTheTwoStepsAreRejected() {
        Scenario scenario = scenario();
        LeagueEconomy economy = scenario.economy();

        assertThatNullPointerException().isThrownBy(() -> builder.paySalaries(null, scenario.nextLeague()));
        assertThatNullPointerException().isThrownBy(() -> builder.paySalaries(economy, null));
        assertThatNullPointerException().isThrownBy(
                () -> builder.buildBeforeSalaries(null, economy, scenario.nextLeague(), scenario.rosters(),
                        scenario.seriesRanks(), NEXT_SEED));
        assertThatNullPointerException().isThrownBy(
                () -> builder.withContractsOfTheNewcomers(null, scenario.nextLeague(), USER_TEAM, List.of(),
                        NEXT_SEED));
        assertThatNullPointerException().isThrownBy(
                () -> builder.withEntryContractsOfTheNewcomers(null, scenario.nextLeague(), USER_TEAM, List.of(), 2));
    }

    @Test
    void aDifferentSeedGivesDifferentContractsToTheNewcomers() {
        Scenario scenario = scenario();

        LeagueEconomy first = scenario.nextEconomy(NEXT_SEED);
        LeagueEconomy second = scenario.nextEconomy(NEXT_SEED + 1);

        assertThat(second.contracts()).isNotEqualTo(first.contracts());
    }

    @Test
    void anEconomyThatIsNotOpenBuildsNothing() {
        Scenario scenario = scenario();

        LeagueEconomy next = builder.build(scenario.finished(), LeagueEconomy.none(), scenario.nextLeague(), scenario.rosters(),
                scenario.seriesRanks(), NEXT_SEED);

        assertThat(next.isOpen()).isFalse();
        assertThat(next).isEqualTo(LeagueEconomy.none());
    }

    @Test
    void aPlayerWhoStaysWithAnExpiringContractAndNoRenewalIsRefused() {
        Scenario scenario = scenario();
        Map<String, RosterEvolution> rostersWithoutTheRelease = evolveAll(scenario.league(), Set.of());
        League leagueWithoutTheRelease = nextLeagueOf(scenario.league(), rostersWithoutTheRelease);

        assertThatIllegalStateException()
                .isThrownBy(() -> builder.build(scenario.finished(), scenario.economy(), leagueWithoutTheRelease, rostersWithoutTheRelease,
                        scenario.seriesRanks(), NEXT_SEED))
                .withMessageContaining("expires without a renewal")
                .withMessageContaining(String.valueOf(EXPIRING.value()));
    }

    @Test
    void aTeamWithoutSeriesRankIsRefused() {
        Scenario scenario = scenario();
        Map<String, Integer> withoutTheUserTeam = new LinkedHashMap<>(scenario.seriesRanks());
        withoutTheUserTeam.remove(USER_TEAM);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> builder.build(scenario.finished(), scenario.economy(), scenario.nextLeague(),
                        scenario.rosters(), withoutTheUserTeam, NEXT_SEED))
                .withMessageContaining("no series rank")
                .withMessageContaining(USER_TEAM);
    }

    @Test
    void missingPartsAreRejected() {
        Scenario scenario = scenario();
        Season finished = scenario.finished();
        LeagueEconomy economy = scenario.economy();

        assertThatNullPointerException().isThrownBy(
                () -> builder.build(null, economy, scenario.nextLeague(), scenario.rosters(), scenario.seriesRanks(),
                        NEXT_SEED));
        assertThatNullPointerException().isThrownBy(
                () -> builder.build(finished, null, scenario.nextLeague(), scenario.rosters(), scenario.seriesRanks(),
                        NEXT_SEED));
        assertThatNullPointerException().isThrownBy(
                () -> builder.build(finished, economy, null, scenario.rosters(), scenario.seriesRanks(),
                        NEXT_SEED));
        assertThatNullPointerException().isThrownBy(
                () -> builder.build(finished, economy, scenario.nextLeague(), null, scenario.seriesRanks(),
                        NEXT_SEED));
        assertThatNullPointerException().isThrownBy(
                () -> builder.build(finished, economy, scenario.nextLeague(), scenario.rosters(), null, NEXT_SEED));
        assertThatNullPointerException().isThrownBy(
                () -> NextSeasonEconomyBuilder.of(null, FirstSeasonEconomies.generator()));
        assertThatNullPointerException().isThrownBy(() -> NextSeasonEconomyBuilder.of(PROFILE, null));
    }

    private Scenario scenario() {
        League league = LEAGUE;
        LeagueEconomy opened = FirstSeasonEconomies.builder().build(league, LEAGUE_SEED, 1);
        ContractBook contracts = opened.contracts()
                .with(EXPIRING, new PlayerContract(300, 1))
                .with(RENEWED, new PlayerContract(400, 1, new AgreedRenewal(500, 2)))
                .with(TWO_YEARS, new PlayerContract(200, 2))
                .with(THREE_YEARS, new PlayerContract(150, 3))
                .with(RETIRING, new PlayerContract(999, 1));
        LeagueEconomy economy = opened.withContracts(contracts);
        Set<String> released = Set.of(EXPIRING_NAME);
        Map<String, RosterEvolution> rosters = evolveAll(league, released);
        Map<String, Integer> seriesRanks = seriesRanksOf(league);
        Season finished = new Season(league);
        League next = nextLeagueOf(league, rosters);
        return new Scenario(league, next, finished, economy, rosters, seriesRanks);
    }

    private static int quarterOf(int payroll) {
        return payroll * 25 / 100;
    }

    private static int capOf(int payroll, int seriesIncome) {
        return Math.max(quarterOf(payroll), seriesIncome - payroll);
    }

    private Map<String, RosterEvolution> evolveAll(League league, Set<String> releasedOfTheUserTeam) {
        EvolutionProfile profile = EvolutionProfile.defaults();
        RosterEvolver evolver = new RosterEvolver(new PlayerEvolver(profile), new RetirementRule(profile),
                ReplacementPlayerGenerator.standard(), profile);
        Map<String, RosterEvolution> rosters = new LinkedHashMap<>();
        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(league)) {
            Set<String> retiredNames = retiredNamesOf(team);
            Set<String> releasedNames = releasedNamesOf(team, releasedOfTheUserTeam);
            RosterEvolution roster = evolver.evolve(team, RatingLedger.EMPTY, NEXT_SEED, retiredNames,
                    releasedNames);
            rosters.put(team.name(), roster);
        }
        return rosters;
    }

    private Set<String> retiredNamesOf(LeagueTeam team) {
        Set<String> names = new LinkedHashSet<>();
        if (team.name().equals(RETIRING_TEAM)) {
            names.add(RETIRING_NAME);
        }
        return names;
    }

    private Set<String> releasedNamesOf(LeagueTeam team, Set<String> releasedOfTheUserTeam) {
        Set<String> names = new LinkedHashSet<>();
        if (team.name().equals(USER_TEAM)) {
            names.addAll(releasedOfTheUserTeam);
        }
        return names;
    }

    private Map<String, Integer> seriesRanksOf(League league) {
        Map<String, Integer> ranks = new LinkedHashMap<>();
        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(league)) {
            ranks.put(team.name(), LOWER_SERIES);
        }
        for (String upperTeam : List.of(EconomySeasons.ALPHA, EconomySeasons.BRAVO, EconomySeasons.CHARLIE,
                PROMOTED_TEAM)) {
            ranks.put(upperTeam, UPPER_SERIES);
        }
        return ranks;
    }

    private static PlayerId idOf(String teamName, String role) {
        return LEAGUE.idOf(teamName, teamName + " " + role);
    }

    private League nextLeagueOf(League previous, Map<String, RosterEvolution> rosters) {
        int nextId = previous.nextPlayerId();
        List<LeagueGroup> groups = new ArrayList<>();
        for (LeagueGroup group : previous.groups()) {
            List<LeagueTeam> teams = new ArrayList<>();
            for (LeagueTeam team : teamsAfterTheExchange(previous, group)) {
                RosterEvolution roster = rosters.get(team.name());
                List<String> arrivedNames = roster.arrived().stream()
                        .map(Player::name)
                        .toList();
                List<PlayerId> ids = new ArrayList<>();
                for (Player player : roster.squad().players()) {
                    if (arrivedNames.contains(player.name())) {
                        ids.add(PlayerId.of(nextId));
                        nextId++;
                    } else {
                        ids.add(team.idOf(player.name()));
                    }
                }
                teams.add(new LeagueTeam(roster.squad(), team.tier(), ids));
            }
            groups.add(new LeagueGroup(group.division(), group.index(), teams, calendarOf(teams)));
        }
        return new League(previous.seed(), groups, previous.userTeamName(), nextId);
    }

    private SeasonCalendar calendarOf(List<LeagueTeam> teams) {
        String[] names = teams.stream()
                .map(LeagueTeam::name)
                .toArray(String[]::new);
        return TestSquads.doubleRoundRobinOfFour(names[0], names[1], names[2], names[3]);
    }

    private List<LeagueTeam> teamsAfterTheExchange(League previous, LeagueGroup group) {
        return group.teams().stream()
                .map(team -> exchangedTeamOf(previous, team))
                .toList();
    }

    private LeagueTeam exchangedTeamOf(League previous, LeagueTeam team) {
        if (team.name().equals(PROMOTED_TEAM)) {
            return previous.teamNamed(EconomySeasons.DELTA);
        }
        if (team.name().equals(EconomySeasons.DELTA)) {
            return previous.teamNamed(PROMOTED_TEAM);
        }
        return team;
    }

    private final class Scenario {

        private final League league;
        private final League nextLeague;
        private final Season finished;
        private final LeagueEconomy economy;
        private final Map<String, RosterEvolution> rosters;
        private final Map<String, Integer> seriesRanks;

        private Scenario(League league, League nextLeague, Season finished, LeagueEconomy economy,
                Map<String, RosterEvolution> rosters, Map<String, Integer> seriesRanks) {
            this.league = league;
            this.nextLeague = nextLeague;
            this.finished = finished;
            this.economy = economy;
            this.rosters = rosters;
            this.seriesRanks = seriesRanks;
        }

        League league() {
            return league;
        }

        League nextLeague() {
            return nextLeague;
        }

        Season finished() {
            return finished;
        }

        LeagueEconomy economy() {
            return economy;
        }

        Map<String, RosterEvolution> rosters() {
            return rosters;
        }

        Map<String, Integer> seriesRanks() {
            return seriesRanks;
        }

        LeagueEconomy nextEconomy() {
            return nextEconomy(NEXT_SEED);
        }

        LeagueEconomy nextEconomy(long seed) {
            return builder.build(finished, economy, nextLeague, rosters, seriesRanks, seed);
        }

        Scenario withAccount(String teamName, int balance, List<FinancialMovement> movements) {
            ClubSize size = economy.account(teamName).size();
            ClubAccount account = new ClubAccount(size, balance, movements);
            LeagueEconomy changed = economy.withAccount(teamName, account);
            return new Scenario(league, nextLeague, finished, changed, rosters, seriesRanks);
        }

        int capOfTheNewSalariesOf(String teamName) {
            return capOf(newSalariesOf(teamName), incomeOf(teamName));
        }

        int incomeOf(String teamName) {
            ClubSize size = economy.account(teamName).size();
            return clubs.seriesIncomeOf(seriesRanks.get(teamName), size);
        }

        Scenario withContract(PlayerId id, PlayerContract contract) {
            ContractBook changedContracts = economy.contracts().with(id, contract);
            LeagueEconomy changed = economy.withContracts(changedContracts);
            return new Scenario(league, nextLeague, finished, changed, rosters, seriesRanks);
        }

        int balanceThatLeaves(String teamName, int cashAfterTheSalaries) {
            return cashAfterTheSalaries + newSalariesOf(teamName) - incomeOf(teamName);
        }

        int newSalariesOf(String teamName) {
            List<PlayerId> playerIds = nextLeague.teamNamed(teamName).playerIds();
            return economyBeforeSalaries().contracts().payrollOf(playerIds);
        }

        LeagueEconomy economyBeforeSalaries() {
            return builder.buildBeforeSalaries(finished, economy, nextLeague, rosters, seriesRanks, NEXT_SEED);
        }

        List<PlayerId> rosterIds() {
            return rosters.values().stream()
                    .flatMap(roster -> roster.squad().players().stream()
                            .map(player -> nextLeague.idOf(roster.teamName(), player.name())))
                    .toList();
        }

        PlayerId idInNextLeague(String playerName) {
            for (RosterEvolution roster : rosters.values()) {
                boolean isInTheRoster = roster.squad().players().stream()
                        .anyMatch(player -> player.name().equals(playerName));
                if (isInTheRoster) {
                    return nextLeague.idOf(roster.teamName(), playerName);
                }
            }
            throw new IllegalStateException("no roster has " + playerName);
        }

        List<Player> newcomers() {
            return rosters.values().stream()
                    .flatMap(roster -> roster.arrived().stream())
                    .toList();
        }
    }
}
