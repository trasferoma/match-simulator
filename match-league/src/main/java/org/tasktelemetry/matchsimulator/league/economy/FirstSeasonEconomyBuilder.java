package org.tasktelemetry.matchsimulator.league.economy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

public final class FirstSeasonEconomyBuilder {

    private static final String CONTRACTS_STREAM = "first season contracts";
    private static final int NO_CLOSED_ROUNDS = 0;
    private static final int NO_BALANCE = 0;
    private static final double PERCENT_DIVISOR = 100;
    private static final List<FinancialMovement> NO_MOVEMENTS = List.of();

    private final ClubFinanceProfile clubs;
    private final InitialContractGenerator contractGenerator;

    private FirstSeasonEconomyBuilder(ClubFinanceProfile clubs, InitialContractGenerator contractGenerator) {
        this.clubs = clubs;
        this.contractGenerator = contractGenerator;
    }

    public static FirstSeasonEconomyBuilder of(EconomyProfile profile, InitialContractGenerator contractGenerator) {
        Objects.requireNonNull(profile, "economy profile must not be null");
        Objects.requireNonNull(contractGenerator, "initial contract generator must not be null");
        return new FirstSeasonEconomyBuilder(profile.clubs(), contractGenerator);
    }

    public LeagueEconomy build(League league, long seed, int seasonNumber) {
        Objects.requireNonNull(league, "league must not be null");
        requirePositiveSeasonNumber(seasonNumber);
        long contractSeed = contractSeedOf(seed, seasonNumber);
        ContractBook contracts = contractsOf(league, contractSeed);
        Map<String, ClubAccount> accounts = openAccountsOf(league, contracts);
        return LeagueEconomy.of(contracts, accounts);
    }

    public ClubAccount reopenedAccount(ClubAccount accumulated, int payroll) {
        Objects.requireNonNull(accumulated, "accumulated account must not be null");
        int budget = accumulated.balanceThousands() + payroll;
        ClubAccount empty = new ClubAccount(accumulated.size(), NO_BALANCE, NO_MOVEMENTS, accumulated.sizeTrack());
        return fundedBy(empty, budget, payroll);
    }

    private ContractBook contractsOf(League league, long contractSeed) {
        Map<PlayerId, PlayerContract> contracts = new LinkedHashMap<>();
        for (LeagueTeam team : teamsOf(league)) {
            addContractsOf(team, contractSeed, contracts);
        }
        return ContractBook.of(contracts);
    }

    private void addContractsOf(LeagueTeam team, long contractSeed, Map<PlayerId, PlayerContract> contracts) {
        String teamName = team.name();
        for (Player player : team.squad().players()) {
            PlayerId id = team.idOf(player.name());
            PlayerContract contract = contractGenerator.contractOf(player, teamName, contractSeed);
            contracts.put(id, contract);
        }
    }

    private Map<String, ClubAccount> openAccountsOf(League league, ContractBook contracts) {
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        for (LeagueTeam team : teamsOf(league)) {
            String teamName = team.name();
            int payroll = contracts.payrollOf(team.playerIds());
            ClubAccount opened = openedAccount(team, payroll);
            ClubAccount account = loggedOnlyForUser(opened, teamName, league);
            accounts.put(teamName, account);
        }
        return accounts;
    }

    private ClubAccount loggedOnlyForUser(ClubAccount opened, String teamName, League league) {
        boolean isUserTeam = teamName.equals(league.userTeamName());
        if (isUserTeam) {
            return opened;
        }
        return opened.withoutLog();
    }

    private ClubAccount openedAccount(LeagueTeam team, int payroll) {
        ClubSize size = clubs.sizeOf(team.tier());
        int budget = openingBudgetOf(size, payroll);
        ClubAccount empty = new ClubAccount(size, NO_BALANCE, NO_MOVEMENTS);
        return fundedBy(empty, budget, payroll);
    }

    private ClubAccount fundedBy(ClubAccount empty, int budget, int payroll) {
        FinancialMovement budgetMovement = movementOf(MovementCause.OPENING_BUDGET, budget, budget);
        int balanceAfterSalaries = budget - payroll;
        FinancialMovement salariesMovement = movementOf(MovementCause.SALARIES, -payroll, balanceAfterSalaries);
        int keptMovements = clubs.keptMovements();
        ClubAccount funded = empty.withMovement(budgetMovement, keptMovements);
        return funded.withMovement(salariesMovement, keptMovements);
    }

    private int openingBudgetOf(ClubSize size, int payroll) {
        int marginPercent = clubs.openingMarginPercentOf(size);
        double factor = (PERCENT_DIVISOR + marginPercent) / PERCENT_DIVISOR;
        long budget = Math.round(payroll * factor);
        return Math.toIntExact(budget);
    }

    private FinancialMovement movementOf(MovementCause cause, int amount, int balanceAfter) {
        List<String> noArguments = List.of();
        return new FinancialMovement(cause, amount, balanceAfter, NO_CLOSED_ROUNDS, noArguments);
    }

    private List<LeagueTeam> teamsOf(League league) {
        return league.groups().stream()
                .map(LeagueGroup::teams)
                .flatMap(List::stream)
                .toList();
    }

    private static long contractSeedOf(long seed, int seasonNumber) {
        long streamId = SeedMixer.ofText(CONTRACTS_STREAM);
        long streamSeed = SeedMixer.mix(seed, streamId);
        return SeedMixer.mix(streamSeed, seasonNumber);
    }

    private static void requirePositiveSeasonNumber(int seasonNumber) {
        if (seasonNumber <= 0) {
            throw new IllegalArgumentException("season number must be positive, found " + seasonNumber);
        }
    }
}
