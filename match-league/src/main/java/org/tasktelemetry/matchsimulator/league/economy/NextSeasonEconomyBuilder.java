package org.tasktelemetry.matchsimulator.league.economy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class NextSeasonEconomyBuilder {

    private static final String CONTRACTS_STREAM = "next season contracts";
    private static final int NO_CLOSED_ROUNDS = 0;

    private final ClubFinanceProfile clubs;
    private final InitialContractGenerator contractGenerator;

    private NextSeasonEconomyBuilder(ClubFinanceProfile clubs, InitialContractGenerator contractGenerator) {
        this.clubs = clubs;
        this.contractGenerator = contractGenerator;
    }

    public static NextSeasonEconomyBuilder of(EconomyProfile profile, InitialContractGenerator contractGenerator) {
        Objects.requireNonNull(profile, "economy profile must not be null");
        Objects.requireNonNull(contractGenerator, "initial contract generator must not be null");
        return new NextSeasonEconomyBuilder(profile.clubs(), contractGenerator);
    }

    public LeagueEconomy build(Season finished, LeagueEconomy economyWithRenewals,
            Map<String, RosterEvolution> rosters, Map<String, Integer> nextSeriesRankByTeam, long seed) {
        Objects.requireNonNull(finished, "finished season must not be null");
        Objects.requireNonNull(economyWithRenewals, "economy with renewals must not be null");
        Objects.requireNonNull(rosters, "rosters must not be null");
        Objects.requireNonNull(nextSeriesRankByTeam, "next series rank by team must not be null");
        if (!economyWithRenewals.isOpen()) {
            return LeagueEconomy.none();
        }
        long contractSeed = contractSeedOf(seed);
        ContractBook contracts = nextContractsOf(economyWithRenewals.contracts(), rosters, contractSeed);
        String userTeamName = finished.league().userTeamName();
        Map<String, ClubAccount> accounts = nextAccountsOf(economyWithRenewals, rosters, nextSeriesRankByTeam,
                contracts, userTeamName);
        return LeagueEconomy.of(contracts, accounts);
    }

    private ContractBook nextContractsOf(ContractBook previous, Map<String, RosterEvolution> rosters,
            long contractSeed) {
        Map<PlayerKey, PlayerContract> contracts = new LinkedHashMap<>();
        for (RosterEvolution roster : rosters.values()) {
            addContractsOf(roster, previous, contractSeed, contracts);
        }
        return ContractBook.of(contracts);
    }

    private void addContractsOf(RosterEvolution roster, ContractBook previous, long contractSeed,
            Map<PlayerKey, PlayerContract> contracts) {
        String teamName = roster.teamName();
        for (Player player : roster.squad().players()) {
            PlayerKey key = new PlayerKey(teamName, player.name());
            PlayerContract contract = contractOfSquadMember(player, key, roster, previous, contractSeed);
            contracts.put(key, contract);
        }
    }

    private PlayerContract contractOfSquadMember(Player player, PlayerKey key, RosterEvolution roster,
            ContractBook previous, long contractSeed) {
        if (isNewcomer(player, roster)) {
            return contractGenerator.contractOf(player, roster.teamName(), contractSeed);
        }
        PlayerContract previousContract = previous.contractOf(key)
                .orElseThrow(() -> new IllegalStateException("the economy has no contract for " + key));
        return carriedOver(previousContract, key);
    }

    private boolean isNewcomer(Player player, RosterEvolution roster) {
        List<Player> arrived = roster.arrived();
        return arrived.stream()
                .anyMatch(newcomer -> newcomer.name().equals(player.name()));
    }

    private PlayerContract carriedOver(PlayerContract contract, PlayerKey key) {
        Optional<AgreedRenewal> renewal = contract.renewal();
        if (renewal.isPresent()) {
            return contractOf(renewal.get());
        }
        if (contract.isExpiring()) {
            throw new IllegalStateException("the contract of " + key + " expires without a renewal,"
                    + " so the player must leave the roster");
        }
        int remainingYears = contract.yearsLeft() - 1;
        return new PlayerContract(contract.salaryThousands(), remainingYears);
    }

    private PlayerContract contractOf(AgreedRenewal renewal) {
        return new PlayerContract(renewal.salaryThousands(), renewal.years());
    }

    private Map<String, ClubAccount> nextAccountsOf(LeagueEconomy previous, Map<String, RosterEvolution> rosters,
            Map<String, Integer> nextSeriesRankByTeam, ContractBook contracts, String userTeamName) {
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        for (String teamName : rosters.keySet()) {
            int seriesRank = seriesRankOf(teamName, nextSeriesRankByTeam);
            int payroll = contracts.payrollOf(teamName);
            ClubAccount previousAccount = previous.account(teamName);
            ClubAccount settled = settledAccount(previousAccount, seriesRank, payroll);
            ClubAccount account = loggedOnlyForUser(settled, teamName, userTeamName);
            accounts.put(teamName, account);
        }
        return accounts;
    }

    private ClubAccount settledAccount(ClubAccount previous, int seriesRank, int payroll) {
        int seriesIncome = clubs.seriesIncomeOf(seriesRank, previous.size());
        ClubAccount credited = posted(previous, MovementCause.SERIES_SHARE, seriesIncome);
        return posted(credited, MovementCause.SALARIES, -payroll);
    }

    private ClubAccount posted(ClubAccount account, MovementCause cause, int amount) {
        int balanceAfter = account.balanceThousands() + amount;
        List<String> noArguments = List.of();
        FinancialMovement movement = new FinancialMovement(cause, amount, balanceAfter, NO_CLOSED_ROUNDS,
                noArguments);
        return account.withMovement(movement, clubs.keptMovements());
    }

    private ClubAccount loggedOnlyForUser(ClubAccount settled, String teamName, String userTeamName) {
        boolean isUserTeam = teamName.equals(userTeamName);
        if (isUserTeam) {
            return settled;
        }
        return settled.withoutLog();
    }

    private int seriesRankOf(String teamName, Map<String, Integer> nextSeriesRankByTeam) {
        Integer seriesRank = nextSeriesRankByTeam.get(teamName);
        if (seriesRank == null) {
            throw new IllegalArgumentException("no series rank for team " + teamName);
        }
        return seriesRank;
    }

    private static long contractSeedOf(long seed) {
        long streamId = SeedMixer.ofText(CONTRACTS_STREAM);
        return SeedMixer.mix(seed, streamId);
    }
}
