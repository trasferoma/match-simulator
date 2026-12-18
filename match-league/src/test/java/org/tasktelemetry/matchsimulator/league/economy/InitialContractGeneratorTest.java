package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

class InitialContractGeneratorTest {

    private static final long LEAGUE_SEED = 31L;
    private static final long CONTRACT_SEED = 77L;
    private static final List<Long> SEEDS = List.of(31L, 32L, 33L, 34L);
    private static final double MAXIMUM_ONE_YEAR_SHARE = 0.20;

    private final InitialContractGenerator generator = FirstSeasonEconomies.generator();
    private final PlayerValuer valuer = FirstSeasonEconomies.valuer();
    private final int variationPercent = FirstSeasonEconomies.PROFILE.term().initialSalaryVariationPercent();

    @Test
    void theSalaryStaysWithinTheVariationOfThePlayerValue() {
        League league = leagueOf(LEAGUE_SEED);

        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(league)) {
            for (Player player : team.squad().players()) {
                int value = valuer.valueOf(player);
                PlayerContract contract = generator.contractOf(player, team.name(), CONTRACT_SEED);

                double lowest = value * (100 - variationPercent) / 100.0;
                double highest = value * (100 + variationPercent) / 100.0;
                assertThat((double) contract.salaryThousands()).isBetween(lowest - 1, highest + 1);
            }
        }
    }

    @Test
    void someSalariesAreBelowAndSomeAboveTheValueAndTheVariationReachesTheEdges() {
        League league = leagueOf(LEAGUE_SEED);
        double narrowLow = 1 - variationPercent / 100.0 * 0.8;
        double narrowHigh = 1 + variationPercent / 100.0 * 0.8;
        int reachingBelow = 0;
        int reachingAbove = 0;

        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(league)) {
            for (Player player : team.squad().players()) {
                double value = valuer.valueOf(player);
                double ratio = generator.contractOf(player, team.name(), CONTRACT_SEED).salaryThousands() / value;
                reachingBelow += ratio < narrowLow ? 1 : 0;
                reachingAbove += ratio > narrowHigh ? 1 : 0;
            }
        }

        assertThat(reachingBelow).isGreaterThan(0);
        assertThat(reachingAbove).isGreaterThan(0);
    }

    @Test
    void thePlayersWhoPreferOneYearMostOftenGetThreeAndRarelyStayAtOne() {
        PreferredTermRule termRule = PreferredTermRule.of(FirstSeasonEconomies.PROFILE.term(), valuer);
        int atOneYear = 0;
        int atThreeYears = 0;

        for (long seed : SEEDS) {
            for (LeagueTeam team : FirstSeasonEconomies.teamsOf(leagueOf(seed))) {
                for (Player player : team.squad().players()) {
                    boolean prefersOneYear = termRule.yearsFor(player) == PlayerContract.MIN_YEARS;
                    int years = generator.contractOf(player, team.name(), seed).yearsLeft();
                    atOneYear += prefersOneYear && years == PlayerContract.MIN_YEARS ? 1 : 0;
                    atThreeYears += prefersOneYear && years == PlayerContract.MAX_YEARS ? 1 : 0;
                }
            }
        }

        assertThat(atThreeYears).isGreaterThan(atOneYear);
    }

    @Test
    void theYearsAreBetweenOneAndThreeAndNeverBelowThePreferredOnes() {
        League league = leagueOf(LEAGUE_SEED);
        PreferredTermRule termRule = PreferredTermRule.of(FirstSeasonEconomies.PROFILE.term(), valuer);

        for (LeagueTeam team : FirstSeasonEconomies.teamsOf(league)) {
            for (Player player : team.squad().players()) {
                PlayerContract contract = generator.contractOf(player, team.name(), CONTRACT_SEED);

                int preferredYears = termRule.yearsFor(player);
                assertThat(contract.yearsLeft()).isBetween(PlayerContract.MIN_YEARS, PlayerContract.MAX_YEARS);
                assertThat(contract.yearsLeft()).isGreaterThanOrEqualTo(preferredYears);
            }
        }
    }

    @Test
    void theSameSeedGivesTheSameContractAndAnotherSeedChangesSomeContract() {
        League league = leagueOf(LEAGUE_SEED);

        Map<PlayerKey, PlayerContract> first = contractsOf(FirstSeasonEconomies.teamsOf(league), CONTRACT_SEED);
        Map<PlayerKey, PlayerContract> again = contractsOf(FirstSeasonEconomies.teamsOf(league), CONTRACT_SEED);
        Map<PlayerKey, PlayerContract> other = contractsOf(FirstSeasonEconomies.teamsOf(league), CONTRACT_SEED + 1);

        assertThat(again).isEqualTo(first);
        assertThat(other).isNotEqualTo(first);
    }

    @Test
    void theOrderOfTheTeamsDoesNotChangeAnyContract() {
        League league = leagueOf(LEAGUE_SEED);
        List<LeagueTeam> inOrder = FirstSeasonEconomies.teamsOf(league);
        List<LeagueTeam> reversed = new ArrayList<>(inOrder);
        Collections.reverse(reversed);

        Map<PlayerKey, PlayerContract> forward = contractsOf(inOrder, CONTRACT_SEED);
        Map<PlayerKey, PlayerContract> backward = contractsOf(reversed, CONTRACT_SEED);

        assertThat(backward).isEqualTo(forward);
    }

    @Test
    void fewContractsStartWithOneYearOnTheSuppliedLeagueAndOnSeveralSeeds() {
        for (long seed : SEEDS) {
            League league = leagueOf(seed);
            Map<PlayerKey, PlayerContract> contracts = contractsOf(FirstSeasonEconomies.teamsOf(league), seed);

            long oneYear = contracts.values().stream()
                    .filter(PlayerContract::isExpiring)
                    .count();

            double share = (double) oneYear / contracts.size();
            assertThat(share).as("one-year share for seed " + seed).isLessThanOrEqualTo(MAXIMUM_ONE_YEAR_SHARE);
        }
    }

    @Test
    void theNullInputsAreRefused() {
        Player player = FirstSeasonEconomies.teamsOf(leagueOf(LEAGUE_SEED)).get(0).squad().players().get(0);
        PreferredTermRule termRule = PreferredTermRule.of(FirstSeasonEconomies.PROFILE.term(), valuer);

        assertThatNullPointerException().isThrownBy(() -> generator.contractOf(null, "team", 1L));
        assertThatNullPointerException().isThrownBy(() -> generator.contractOf(player, null, 1L));
        assertThatNullPointerException()
                .isThrownBy(() -> InitialContractGenerator.of(null, valuer, termRule));
        assertThatNullPointerException()
                .isThrownBy(() -> InitialContractGenerator.of(FirstSeasonEconomies.PROFILE, null, termRule));
        assertThatNullPointerException()
                .isThrownBy(() -> InitialContractGenerator.of(FirstSeasonEconomies.PROFILE, valuer, null));
    }

    @Test
    void theEntryContractHasTheMinimumSalaryOfTheProfileAndTheGivenYears() {
        int otherMinimum = FirstSeasonEconomies.PROFILE.value().minimumThousands() + 30;
        InitialContractGenerator custom = generatorWithMinimum(otherMinimum);

        PlayerContract contract = custom.entryContractOf(2);

        assertThat(contract).isEqualTo(new PlayerContract(otherMinimum, 2));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 4, -1})
    void anEntryContractWithYearsOutsideOneToThreeIsRefused(int years) {
        assertThatIllegalArgumentException().isThrownBy(() -> generator.entryContractOf(years));
    }

    private InitialContractGenerator generatorWithMinimum(int minimumThousands) {
        EconomyProfile base = FirstSeasonEconomies.PROFILE;
        ValueProfile baseValue = base.value();
        ValueProfile value = new ValueProfile(minimumThousands, baseValue.maximumThousands(),
                baseValue.youthPremiumByAge(), baseValue.ageDiscountByAge(), baseValue.talentWeight());
        EconomyProfile profile = new EconomyProfile(value, base.term(), base.demand(), base.clubs(),
                base.revenue(), base.renewal());
        PreferredTermRule termRule = PreferredTermRule.of(profile.term(), valuer);
        return InitialContractGenerator.of(profile, valuer, termRule);
    }

    private Map<PlayerKey, PlayerContract> contractsOf(List<LeagueTeam> teams, long seed) {
        Map<PlayerKey, PlayerContract> contracts = new LinkedHashMap<>();
        for (LeagueTeam team : teams) {
            for (Player player : team.squad().players()) {
                PlayerKey key = new PlayerKey(team.name(), player.name());
                contracts.put(key, generator.contractOf(player, team.name(), seed));
            }
        }
        return contracts;
    }

    private League leagueOf(long seed) {
        return LeagueFactory.standard().generated(seed);
    }
}
