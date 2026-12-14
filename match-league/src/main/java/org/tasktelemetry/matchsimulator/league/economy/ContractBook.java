package org.tasktelemetry.matchsimulator.league.economy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

public final class ContractBook {

    public static final ContractBook EMPTY = withoutEntries();

    private final SortedMap<PlayerKey, PlayerContract> contracts;

    private ContractBook(SortedMap<PlayerKey, PlayerContract> contracts) {
        this.contracts = Collections.unmodifiableSortedMap(contracts);
    }

    private static ContractBook withoutEntries() {
        SortedMap<PlayerKey, PlayerContract> noEntries = new TreeMap<>();
        return new ContractBook(noEntries);
    }

    public static ContractBook of(Map<PlayerKey, PlayerContract> entries) {
        Objects.requireNonNull(entries, "contract entries must not be null");
        SortedMap<PlayerKey, PlayerContract> sorted = new TreeMap<>();
        for (Map.Entry<PlayerKey, PlayerContract> entry : entries.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "contract entries must not contain a null key");
            Objects.requireNonNull(entry.getValue(), "contract entries must not contain a null value");
            sorted.put(entry.getKey(), entry.getValue());
        }
        return new ContractBook(sorted);
    }

    public Optional<PlayerContract> contractOf(PlayerKey key) {
        Objects.requireNonNull(key, "player key must not be null");
        PlayerContract contract = contracts.get(key);
        return Optional.ofNullable(contract);
    }

    public ContractBook with(PlayerKey key, PlayerContract contract) {
        Objects.requireNonNull(key, "player key must not be null");
        Objects.requireNonNull(contract, "player contract must not be null");
        return replacing(key, contract);
    }

    public ContractBook without(PlayerKey key) {
        Objects.requireNonNull(key, "player key must not be null");
        SortedMap<PlayerKey, PlayerContract> updated = new TreeMap<>(contracts);
        updated.remove(key);
        return new ContractBook(updated);
    }

    public ContractBook withRenewal(PlayerKey key, AgreedRenewal renewal) {
        Objects.requireNonNull(key, "player key must not be null");
        PlayerContract current = contracts.get(key);
        if (current == null) {
            throw new IllegalArgumentException("no contract to renew for " + key);
        }
        PlayerContract renewed = current.withRenewal(renewal);
        return replacing(key, renewed);
    }

    public int payrollOf(String teamName) {
        Objects.requireNonNull(teamName, "team name must not be null");
        int payroll = 0;
        for (Map.Entry<PlayerKey, PlayerContract> entry : contracts.entrySet()) {
            if (entry.getKey().teamName().equals(teamName)) {
                payroll += entry.getValue().salaryThousands();
            }
        }
        return payroll;
    }

    public List<PlayerKey> expiringWithoutRenewal(String teamName) {
        Objects.requireNonNull(teamName, "team name must not be null");
        List<PlayerKey> expiring = new ArrayList<>();
        for (Map.Entry<PlayerKey, PlayerContract> entry : contracts.entrySet()) {
            PlayerContract contract = entry.getValue();
            boolean ofTeam = entry.getKey().teamName().equals(teamName);
            boolean isOpen = contract.isExpiring() && !contract.hasRenewal();
            if (ofTeam && isOpen) {
                expiring.add(entry.getKey());
            }
        }
        return expiring;
    }

    public SortedMap<PlayerKey, PlayerContract> entries() {
        return contracts;
    }

    private ContractBook replacing(PlayerKey key, PlayerContract contract) {
        SortedMap<PlayerKey, PlayerContract> updated = new TreeMap<>(contracts);
        updated.put(key, contract);
        return new ContractBook(updated);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ContractBook book && contracts.equals(book.contracts);
    }

    @Override
    public int hashCode() {
        return contracts.hashCode();
    }

    @Override
    public String toString() {
        return "ContractBook" + contracts;
    }
}
