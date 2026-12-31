package org.tasktelemetry.matchsimulator.league.economy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class NextSeasonEconomyBuilder {

    private static final String CONTRACTS_STREAM = "next season contracts";
    private static final int NO_CLOSED_ROUNDS = 0;
    private static final int NO_SALARIES_DUE = 0;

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

    public LeagueEconomy build(Season finished, LeagueEconomy economyWithRenewals, League next,
            Map<String, RosterEvolution> rosters, Map<String, Integer> nextSeriesRankByTeam, long seed) {
        LeagueEconomy beforeSalaries = buildBeforeSalaries(finished, economyWithRenewals, next, rosters,
                nextSeriesRankByTeam, seed);
        return paySalaries(beforeSalaries, next);
    }

    public LeagueEconomy buildBeforeSalaries(Season finished, LeagueEconomy economyWithRenewals, League next,
            Map<String, RosterEvolution> rosters, Map<String, Integer> nextSeriesRankByTeam, long seed) {
        Objects.requireNonNull(finished, "finished season must not be null");
        Objects.requireNonNull(economyWithRenewals, "economy with renewals must not be null");
        Objects.requireNonNull(next, "next league must not be null");
        Objects.requireNonNull(rosters, "rosters must not be null");
        Objects.requireNonNull(nextSeriesRankByTeam, "next series rank by team must not be null");
        if (!economyWithRenewals.isOpen()) {
            return LeagueEconomy.none();
        }
        long contractSeed = contractSeedOf(seed);
        ContractBook contracts = nextContractsOf(economyWithRenewals.contracts(), next, rosters, contractSeed);
        Map<String, ClubAccount> accounts = accountsWithTheShare(economyWithRenewals, rosters,
                nextSeriesRankByTeam);
        LeagueEconomy credited = LeagueEconomy.of(contracts, accounts);
        return withoutTheExcessCashOfTheComputerClubs(credited, next);
    }

    public LeagueEconomy paySalaries(LeagueEconomy economy, League league) {
        Objects.requireNonNull(economy, "economy must not be null");
        Objects.requireNonNull(league, "league must not be null");
        if (!economy.isOpen()) {
            return LeagueEconomy.none();
        }
        String userTeamName = league.userTeamName();
        SeriesLadder ladder = SeriesLadder.of(league);
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        for (String teamName : economy.accounts().keySet()) {
            List<PlayerId> playerIds = league.teamNamed(teamName).playerIds();
            int payroll = economy.contracts().payrollOf(playerIds);
            ClubAccount current = economy.account(teamName);
            ClubAccount paid = posted(current, MovementCause.SALARIES, -payroll);
            int seriesIncome = seriesIncomeOf(ladder, teamName, current);
            ClubAccount capped = withoutTheExcessCash(paid, NO_SALARIES_DUE, payroll, seriesIncome);
            ClubAccount account = loggedOnlyForUser(capped, teamName, userTeamName);
            accounts.put(teamName, account);
        }
        return LeagueEconomy.of(economy.contracts(), accounts);
    }

    public LeagueEconomy withContractsOfTheNewcomers(LeagueEconomy economy, League league, String teamName,
            List<Player> newcomers, long seed) {
        Objects.requireNonNull(economy, "economy must not be null");
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(newcomers, "newcomers must not be null");
        long contractSeed = contractSeedOf(seed);
        ContractBook contracts = economy.contracts();
        for (Player newcomer : newcomers) {
            PlayerId id = league.idOf(teamName, newcomer.name());
            PlayerContract contract = contractGenerator.contractOf(newcomer, teamName, contractSeed);
            contracts = contracts.with(id, contract);
        }
        return economy.withContracts(contracts);
    }

    public LeagueEconomy withEntryContractsOfTheNewcomers(LeagueEconomy economy, League league, String teamName,
            List<Player> newcomers, int years) {
        Objects.requireNonNull(economy, "economy must not be null");
        Objects.requireNonNull(league, "league must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(newcomers, "newcomers must not be null");
        PlayerContract entryContract = contractGenerator.entryContractOf(years);
        ContractBook contracts = economy.contracts();
        for (Player newcomer : newcomers) {
            PlayerId id = league.idOf(teamName, newcomer.name());
            contracts = contracts.with(id, entryContract);
        }
        return economy.withContracts(contracts);
    }

    private ContractBook nextContractsOf(ContractBook previous, League next, Map<String, RosterEvolution> rosters,
            long contractSeed) {
        Map<PlayerId, PlayerContract> contracts = new LinkedHashMap<>();
        for (RosterEvolution roster : rosters.values()) {
            addContractsOf(roster, previous, next, contractSeed, contracts);
        }
        return ContractBook.of(contracts);
    }

    private void addContractsOf(RosterEvolution roster, ContractBook previous, League next, long contractSeed,
            Map<PlayerId, PlayerContract> contracts) {
        String teamName = roster.teamName();
        for (Player player : roster.squad().players()) {
            PlayerId id = next.idOf(teamName, player.name());
            PlayerContract contract = contractOfSquadMember(player, id, roster, previous, contractSeed);
            contracts.put(id, contract);
        }
    }

    private PlayerContract contractOfSquadMember(Player player, PlayerId id, RosterEvolution roster,
            ContractBook previous, long contractSeed) {
        if (isNewcomer(player, roster)) {
            return contractGenerator.contractOf(player, roster.teamName(), contractSeed);
        }
        PlayerContract previousContract = previous.contractOf(id)
                .orElseThrow(() -> new IllegalStateException("the economy has no contract for " + id));
        return carriedOver(previousContract, id);
    }

    private boolean isNewcomer(Player player, RosterEvolution roster) {
        List<Player> arrived = roster.arrived();
        return arrived.stream()
                .anyMatch(newcomer -> newcomer.name().equals(player.name()));
    }

    private PlayerContract carriedOver(PlayerContract contract, PlayerId id) {
        Optional<AgreedRenewal> renewal = contract.renewal();
        if (renewal.isPresent()) {
            return contractOf(renewal.get());
        }
        if (contract.isExpiring()) {
            throw new IllegalStateException("the contract of " + id + " expires without a renewal,"
                    + " so the player must leave the roster");
        }
        int remainingYears = contract.yearsLeft() - 1;
        return new PlayerContract(contract.salaryThousands(), remainingYears);
    }

    private PlayerContract contractOf(AgreedRenewal renewal) {
        return new PlayerContract(renewal.salaryThousands(), renewal.years());
    }

    private Map<String, ClubAccount> accountsWithTheShare(LeagueEconomy previous,
            Map<String, RosterEvolution> rosters, Map<String, Integer> nextSeriesRankByTeam) {
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        for (String teamName : rosters.keySet()) {
            int seriesRank = seriesRankOf(teamName, nextSeriesRankByTeam);
            ClubAccount previousAccount = previous.account(teamName);
            int seriesIncome = clubs.seriesIncomeOf(seriesRank, previousAccount.size());
            ClubAccount credited = posted(previousAccount, MovementCause.SERIES_SHARE, seriesIncome);
            accounts.put(teamName, credited);
        }
        return accounts;
    }

    private LeagueEconomy withoutTheExcessCashOfTheComputerClubs(LeagueEconomy economy, League league) {
        String userTeamName = league.userTeamName();
        SeriesLadder ladder = SeriesLadder.of(league);
        LeagueEconomy trimmed = economy;
        for (String teamName : economy.accounts().keySet()) {
            if (!teamName.equals(userTeamName)) {
                List<PlayerId> playerIds = league.teamNamed(teamName).playerIds();
                int payroll = economy.contracts().payrollOf(playerIds);
                ClubAccount current = economy.account(teamName);
                int seriesIncome = seriesIncomeOf(ladder, teamName, current);
                ClubAccount capped = withoutTheExcessCash(current, payroll, payroll, seriesIncome);
                trimmed = trimmed.withAccount(teamName, capped);
            }
        }
        return trimmed;
    }

    private int seriesIncomeOf(SeriesLadder ladder, String teamName, ClubAccount account) {
        LeagueGroup group = ladder.groupOf(teamName);
        int seriesRank = ladder.rankOf(group);
        return clubs.seriesIncomeOf(seriesRank, account.size());
    }

    private ClubAccount withoutTheExcessCash(ClubAccount account, int salariesStillDue, int payroll,
            int seriesIncome) {
        int cashAfterTheSalaries = account.balanceThousands() - salariesStillDue;
        int cashKept = clubs.cashKeptOf(cashAfterTheSalaries, payroll, seriesIncome);
        int excess = cashAfterTheSalaries - cashKept;
        if (excess == 0) {
            return account;
        }
        return posted(account, MovementCause.OWNER_WITHHOLDING, -excess);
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
