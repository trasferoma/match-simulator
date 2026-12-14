package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.evolution.EvolutionProfile;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolver;
import org.tasktelemetry.matchsimulator.league.evolution.RetirementRule;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolver;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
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

    private static final PlayerKey EXPIRING = key(USER_TEAM, "goalkeeper");
    private static final PlayerKey RENEWED = key(USER_TEAM, "defender");
    private static final PlayerKey TWO_YEARS = key(USER_TEAM, "midfielder");
    private static final PlayerKey THREE_YEARS = key(USER_TEAM, "forward");
    private static final PlayerKey RETIRING = key(RETIRING_TEAM, "goalkeeper");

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
        assertThat(next.contracts().entries().keySet()).containsExactlyInAnyOrderElementsOf(scenario.rosterKeys());
        for (Player newcomer : scenario.newcomers()) {
            assertThat(next.contracts().contractOf(key(newcomer.name(), scenario))).isPresent();
        }
    }

    @Test
    void aNewcomerGetsAContractFromItsOwnValueWithTheInitialRules() {
        Scenario scenario = scenario();
        LeagueEconomy next = scenario.nextEconomy();
        int variationPercent = PROFILE.term().initialSalaryVariationPercent();

        for (RosterEvolution roster : scenario.rosters().values()) {
            for (Player newcomer : roster.arrived()) {
                PlayerContract contract = next.contracts().contractOf(new PlayerKey(roster.teamName(),
                        newcomer.name())).orElseThrow();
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
            int payroll = next.contracts().payrollOf(team.name());
            assertThat(next.account(team.name()).balanceThousands())
                    .as(team.name())
                    .isEqualTo(before.balanceThousands() + income - payroll);
        }
    }

    @Test
    void theShareFollowsTheNewSeriesButTheSizeOfTheClubDoesNotChange() {
        Scenario scenario = scenario();
        LeagueEconomy next = scenario.nextEconomy();

        ClubAccount before = scenario.economy().account(PROMOTED_TEAM);
        ClubAccount after = next.account(PROMOTED_TEAM);
        int incomeOfTheUpperSeries = clubs.seriesIncomeOf(UPPER_SERIES, before.size());
        int payroll = next.contracts().payrollOf(PROMOTED_TEAM);
        assertThat(after.size()).isEqualTo(before.size());
        assertThat(after.balanceThousands())
                .isEqualTo(before.balanceThousands() + incomeOfTheUpperSeries - payroll);
    }

    @Test
    void theLogOfTheUserTeamGainsTheShareThenTheSalariesAndTheOtherClubsHaveNoLog() {
        Scenario scenario = scenario();
        LeagueEconomy next = scenario.nextEconomy();

        ClubAccount user = next.account(USER_TEAM);
        List<FinancialMovement> movements = user.movements();
        int payroll = next.contracts().payrollOf(USER_TEAM);
        assertThat(movements).extracting(FinancialMovement::cause)
                .containsExactly(MovementCause.OPENING_BUDGET, MovementCause.SALARIES, MovementCause.SERIES_SHARE,
                        MovementCause.SALARIES);
        assertThat(movements.get(3).amountThousands()).isEqualTo(-payroll);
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
    void aDifferentSeedGivesDifferentContractsToTheNewcomers() {
        Scenario scenario = scenario();

        LeagueEconomy first = scenario.nextEconomy(NEXT_SEED);
        LeagueEconomy second = scenario.nextEconomy(NEXT_SEED + 1);

        assertThat(second.contracts()).isNotEqualTo(first.contracts());
    }

    @Test
    void anEconomyThatIsNotOpenBuildsNothing() {
        Scenario scenario = scenario();

        LeagueEconomy next = builder.build(scenario.finished(), LeagueEconomy.none(), scenario.rosters(),
                scenario.seriesRanks(), NEXT_SEED);

        assertThat(next.isOpen()).isFalse();
        assertThat(next).isEqualTo(LeagueEconomy.none());
    }

    @Test
    void aPlayerWhoStaysWithAnExpiringContractAndNoRenewalIsRefused() {
        Scenario scenario = scenario();
        Map<String, RosterEvolution> rostersWithoutTheRelease = evolveAll(scenario.league(), Set.of());

        assertThatIllegalStateException()
                .isThrownBy(() -> builder.build(scenario.finished(), scenario.economy(), rostersWithoutTheRelease,
                        scenario.seriesRanks(), NEXT_SEED))
                .withMessageContaining("expires without a renewal")
                .withMessageContaining(EXPIRING.playerName());
    }

    @Test
    void aTeamWithoutSeriesRankIsRefused() {
        Scenario scenario = scenario();
        Map<String, Integer> withoutTheUserTeam = new LinkedHashMap<>(scenario.seriesRanks());
        withoutTheUserTeam.remove(USER_TEAM);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> builder.build(scenario.finished(), scenario.economy(), scenario.rosters(),
                        withoutTheUserTeam, NEXT_SEED))
                .withMessageContaining("no series rank")
                .withMessageContaining(USER_TEAM);
    }

    @Test
    void missingPartsAreRejected() {
        Scenario scenario = scenario();
        Season finished = scenario.finished();
        LeagueEconomy economy = scenario.economy();

        assertThatNullPointerException().isThrownBy(
                () -> builder.build(null, economy, scenario.rosters(), scenario.seriesRanks(), NEXT_SEED));
        assertThatNullPointerException().isThrownBy(
                () -> builder.build(finished, null, scenario.rosters(), scenario.seriesRanks(), NEXT_SEED));
        assertThatNullPointerException().isThrownBy(
                () -> builder.build(finished, economy, null, scenario.seriesRanks(), NEXT_SEED));
        assertThatNullPointerException().isThrownBy(
                () -> builder.build(finished, economy, scenario.rosters(), null, NEXT_SEED));
        assertThatNullPointerException().isThrownBy(
                () -> NextSeasonEconomyBuilder.of(null, FirstSeasonEconomies.generator()));
        assertThatNullPointerException().isThrownBy(() -> NextSeasonEconomyBuilder.of(PROFILE, null));
    }

    private Scenario scenario() {
        League league = EconomySeasons.twoSeries(USER_TEAM);
        LeagueEconomy opened = FirstSeasonEconomies.builder().build(league, LEAGUE_SEED, 1);
        ContractBook contracts = opened.contracts()
                .with(EXPIRING, new PlayerContract(300, 1))
                .with(RENEWED, new PlayerContract(400, 1, new AgreedRenewal(500, 2)))
                .with(TWO_YEARS, new PlayerContract(200, 2))
                .with(THREE_YEARS, new PlayerContract(150, 3))
                .with(RETIRING, new PlayerContract(999, 1));
        LeagueEconomy economy = opened.withContracts(contracts);
        Set<String> released = Set.of(EXPIRING.playerName());
        Map<String, RosterEvolution> rosters = evolveAll(league, released);
        Map<String, Integer> seriesRanks = seriesRanksOf(league);
        Season finished = new Season(league);
        return new Scenario(league, finished, economy, rosters, seriesRanks);
    }

    private Map<String, RosterEvolution> evolveAll(League league, Set<String> releasedOfTheUserTeam) {
        EvolutionProfile profile = EvolutionProfile.defaults();
        RosterEvolver evolver = new RosterEvolver(new PlayerEvolver(profile), new RetirementRule(profile),
                ReplacementPlayerGenerator.standard(), profile);
        Map<String, RosterEvolution> rosters = new LinkedHashMap<>();
        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(league)) {
            Set<String> retiredNames = retiredNamesOf(team);
            Set<String> releasedNames = releasedNamesOf(team, releasedOfTheUserTeam);
            RosterEvolution roster = evolver.evolve(team.squad(), RatingLedger.EMPTY, NEXT_SEED, retiredNames,
                    releasedNames);
            rosters.put(team.name(), roster);
        }
        return rosters;
    }

    private Set<String> retiredNamesOf(LeagueTeam team) {
        Set<String> names = new LinkedHashSet<>();
        if (team.name().equals(RETIRING_TEAM)) {
            names.add(RETIRING.playerName());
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
                EconomySeasons.DELTA, PROMOTED_TEAM)) {
            ranks.put(upperTeam, UPPER_SERIES);
        }
        return ranks;
    }

    private static PlayerKey key(String teamName, String role) {
        return new PlayerKey(teamName, teamName + " " + role);
    }

    private static PlayerKey key(String playerName, Scenario scenario) {
        for (RosterEvolution roster : scenario.rosters().values()) {
            boolean isInTheRoster = roster.squad().players().stream()
                    .anyMatch(player -> player.name().equals(playerName));
            if (isInTheRoster) {
                return new PlayerKey(roster.teamName(), playerName);
            }
        }
        throw new IllegalStateException("no roster has " + playerName);
    }

    private final class Scenario {

        private final League league;
        private final Season finished;
        private final LeagueEconomy economy;
        private final Map<String, RosterEvolution> rosters;
        private final Map<String, Integer> seriesRanks;

        private Scenario(League league, Season finished, LeagueEconomy economy,
                Map<String, RosterEvolution> rosters, Map<String, Integer> seriesRanks) {
            this.league = league;
            this.finished = finished;
            this.economy = economy;
            this.rosters = rosters;
            this.seriesRanks = seriesRanks;
        }

        League league() {
            return league;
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
            return builder.build(finished, economy, rosters, seriesRanks, seed);
        }

        List<PlayerKey> rosterKeys() {
            return rosters.values().stream()
                    .flatMap(roster -> roster.squad().players().stream()
                            .map(player -> new PlayerKey(roster.teamName(), player.name())))
                    .toList();
        }

        List<Player> newcomers() {
            return rosters.values().stream()
                    .flatMap(roster -> roster.arrived().stream())
                    .toList();
        }
    }
}
