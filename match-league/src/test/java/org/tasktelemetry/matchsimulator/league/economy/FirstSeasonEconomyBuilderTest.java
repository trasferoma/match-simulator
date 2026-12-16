package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

class FirstSeasonEconomyBuilderTest {

    private static final long LEAGUE_SEED = 31L;
    private static final List<Long> SEEDS = List.of(31L, 32L, 33L, 34L, 35L);
    private static final int FIRST_SEASON = 1;

    private final FirstSeasonEconomyBuilder builder = FirstSeasonEconomies.builder();
    private final ClubFinanceProfile clubs = FirstSeasonEconomies.PROFILE.clubs();

    @Test
    void everyPlayerOfEveryRosterHasAContract() {
        League league = leagueWithUserTeam(LEAGUE_SEED);

        LeagueEconomy economy = builder.build(league, LEAGUE_SEED, FIRST_SEASON);

        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(league)) {
            for (Player player : team.squad().players()) {
                PlayerId id = team.idOf(player.name());
                assertThat(economy.contracts().contractOf(id)).as(id.toString()).isPresent();
            }
        }
        int players = FirstSeasonEconomies.teamsOf(league).stream()
                .mapToInt(team -> team.squad().players().size())
                .sum();
        assertThat(economy.contracts().entries()).hasSize(players);
    }

    @Test
    void theSizeOfTheClubComesFromItsTierThroughTheProfile() {
        League league = leagueWithUserTeam(LEAGUE_SEED);

        LeagueEconomy economy = builder.build(league, LEAGUE_SEED, FIRST_SEASON);

        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(league)) {
            assertThat(economy.account(team.name()).size()).isEqualTo(clubs.sizeOf(team.tier()));
        }
    }

    @Test
    void theBalanceAfterTheSalariesIsTheOpeningMarginOnThePayroll() {
        League league = leagueWithUserTeam(LEAGUE_SEED);

        LeagueEconomy economy = builder.build(league, LEAGUE_SEED, FIRST_SEASON);

        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(league)) {
            ClubAccount account = economy.account(team.name());
            int payroll = economy.contracts().payrollOf(team.playerIds());
            double marginPercent = clubs.openingMarginPercentOf(account.size());
            double expectedBalance = payroll * marginPercent / 100.0;
            assertThat((double) account.balanceThousands()).isBetween(expectedBalance - 1, expectedBalance + 1);
        }
    }

    @Test
    void noGeneratedClubStartsInTheRedOnTheSuppliedLeagueAndOnSeveralSeeds() {
        for (long seed : SEEDS) {
            League league = leagueWithUserTeam(seed);

            LeagueEconomy economy = builder.build(league, seed, FIRST_SEASON);

            for (ClubAccount account : economy.accounts().values()) {
                assertThat(account.balanceThousands()).as("seed " + seed).isGreaterThan(0);
            }
        }
    }

    @Test
    void theClubsDoNotAllStartWithTheSameBudget() {
        League league = leagueWithUserTeam(LEAGUE_SEED);

        LeagueEconomy economy = builder.build(league, LEAGUE_SEED, FIRST_SEASON);

        Set<Integer> balances = new HashSet<>();
        for (ClubAccount account : economy.accounts().values()) {
            balances.add(account.balanceThousands());
        }
        assertThat(balances.size()).isGreaterThan(economy.accounts().size() / 2);
    }

    @Test
    void theLogOfTheUserTeamHoldsTheOpeningBudgetThenTheSalariesAndSumsToTheBalance() {
        League league = leagueWithUserTeam(LEAGUE_SEED);
        String userTeam = league.userTeamName();

        LeagueEconomy economy = builder.build(league, LEAGUE_SEED, FIRST_SEASON);

        ClubAccount account = economy.account(userTeam);
        int payroll = economy.contracts().payrollOf(league.teamNamed(userTeam).playerIds());
        List<FinancialMovement> movements = account.movements();
        assertThat(movements).extracting(FinancialMovement::cause)
                .containsExactly(MovementCause.OPENING_BUDGET, MovementCause.SALARIES);
        assertThat(movements.get(1).amountThousands()).isEqualTo(-payroll);
        int sum = movements.stream()
                .mapToInt(FinancialMovement::amountThousands)
                .sum();
        assertThat(account.balanceThousands()).isEqualTo(sum);
    }

    @Test
    void onlyTheUserTeamHasALogAndALeagueWithoutUserTeamHasNone() {
        League league = leagueWithUserTeam(LEAGUE_SEED);
        League withoutUser = LeagueFactory.standard().generated(LEAGUE_SEED);

        LeagueEconomy withUserEconomy = builder.build(league, LEAGUE_SEED, FIRST_SEASON);
        LeagueEconomy withoutUserEconomy = builder.build(withoutUser, LEAGUE_SEED, FIRST_SEASON);

        for (String teamName : withUserEconomy.accounts().keySet()) {
            boolean isUserTeam = teamName.equals(league.userTeamName());
            assertThat(withUserEconomy.account(teamName).movements().isEmpty()).isEqualTo(!isUserTeam);
        }
        for (ClubAccount account : withoutUserEconomy.accounts().values()) {
            assertThat(account.movements()).isEmpty();
        }
    }

    @Test
    void theSameSeedGivesTheSameEconomyAndAnotherSeedOrSeasonNumberChangesTheContracts() {
        League league = leagueWithUserTeam(LEAGUE_SEED);

        LeagueEconomy first = builder.build(league, LEAGUE_SEED, FIRST_SEASON);
        LeagueEconomy again = builder.build(league, LEAGUE_SEED, FIRST_SEASON);
        LeagueEconomy otherSeed = builder.build(league, LEAGUE_SEED + 1, FIRST_SEASON);
        LeagueEconomy otherSeason = builder.build(league, LEAGUE_SEED, FIRST_SEASON + 1);

        assertThat(again).isEqualTo(first);
        assertThat(otherSeed.contracts()).isNotEqualTo(first.contracts());
        assertThat(otherSeason.contracts()).isNotEqualTo(first.contracts());
    }

    @Test
    void invalidInputsAreRefused() {
        League league = leagueWithUserTeam(LEAGUE_SEED);
        InitialContractGenerator generator = FirstSeasonEconomies.generator();

        assertThatNullPointerException().isThrownBy(() -> builder.build(null, 1L, FIRST_SEASON));
        assertThatIllegalArgumentException().isThrownBy(() -> builder.build(league, 1L, 0))
                .withMessageContaining("season number must be positive");
        assertThatNullPointerException().isThrownBy(() -> FirstSeasonEconomyBuilder.of(null, generator));
        assertThatNullPointerException()
                .isThrownBy(() -> FirstSeasonEconomyBuilder.of(FirstSeasonEconomies.PROFILE, null));
    }

    private League leagueWithUserTeam(long seed) {
        League league = LeagueFactory.standard().generated(seed);
        String firstTeam = FirstSeasonEconomies.teamsOf(league).get(0).name();
        return league.withUserTeam(firstTeam);
    }
}
