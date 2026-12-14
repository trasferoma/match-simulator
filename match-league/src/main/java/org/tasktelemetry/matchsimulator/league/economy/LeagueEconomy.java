package org.tasktelemetry.matchsimulator.league.economy;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class LeagueEconomy {

    private static final LeagueEconomy NONE = withoutAccounts();

    private final ContractBook contracts;
    private final SortedMap<String, ClubAccount> accounts;

    private LeagueEconomy(ContractBook contracts, SortedMap<String, ClubAccount> accounts) {
        this.contracts = contracts;
        this.accounts = Collections.unmodifiableSortedMap(accounts);
    }

    private static LeagueEconomy withoutAccounts() {
        SortedMap<String, ClubAccount> noAccounts = new TreeMap<>();
        return new LeagueEconomy(ContractBook.EMPTY, noAccounts);
    }

    public static LeagueEconomy none() {
        return NONE;
    }

    public static LeagueEconomy of(ContractBook contracts, Map<String, ClubAccount> accounts) {
        Objects.requireNonNull(contracts, "contracts must not be null");
        Objects.requireNonNull(accounts, "accounts must not be null");
        SortedMap<String, ClubAccount> sorted = new TreeMap<>();
        for (Map.Entry<String, ClubAccount> entry : accounts.entrySet()) {
            requireNamedAccount(entry);
            sorted.put(entry.getKey(), entry.getValue());
        }
        requireAccountForEveryTeamWithContracts(contracts, sorted);
        return new LeagueEconomy(contracts, sorted);
    }

    public boolean isOpen() {
        return !accounts.isEmpty();
    }

    public ContractBook contracts() {
        return contracts;
    }

    public ClubAccount account(String teamName) {
        Objects.requireNonNull(teamName, "team name must not be null");
        ClubAccount account = accounts.get(teamName);
        if (account == null) {
            throw new IllegalArgumentException("no account for team " + teamName);
        }
        return account;
    }

    public SortedMap<String, ClubAccount> accounts() {
        return accounts;
    }

    public LeagueEconomy withContracts(ContractBook updatedContracts) {
        return of(updatedContracts, accounts);
    }

    public LeagueEconomy withAccount(String teamName, ClubAccount account) {
        Map<String, ClubAccount> updated = new LinkedHashMap<>(accounts);
        updated.put(teamName, account);
        return of(contracts, updated);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof LeagueEconomy economy && contracts.equals(economy.contracts)
                && accounts.equals(economy.accounts);
    }

    @Override
    public int hashCode() {
        return Objects.hash(contracts, accounts);
    }

    @Override
    public String toString() {
        return "LeagueEconomy" + accounts;
    }

    private static void requireNamedAccount(Map.Entry<String, ClubAccount> entry) {
        String teamName = Objects.requireNonNull(entry.getKey(), "accounts must not contain a null team name");
        Objects.requireNonNull(entry.getValue(), "accounts must not contain a null account");
        if (teamName.isBlank()) {
            throw new IllegalArgumentException("an account team name must not be blank");
        }
    }

    private static void requireAccountForEveryTeamWithContracts(ContractBook contracts,
            SortedMap<String, ClubAccount> accounts) {
        Set<PlayerKey> contractedPlayers = contracts.entries().keySet();
        for (PlayerKey key : contractedPlayers) {
            String teamName = key.teamName();
            if (!accounts.containsKey(teamName)) {
                throw new IllegalArgumentException("team " + teamName + " has contracts but no account");
            }
        }
    }
}
