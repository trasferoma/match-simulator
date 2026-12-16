package org.tasktelemetry.matchsimulator.league.economy;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public final class ContractBook {

    public static final ContractBook EMPTY = withoutEntries();

    private final SortedMap<PlayerId, PlayerContract> contracts;

    private ContractBook(SortedMap<PlayerId, PlayerContract> contracts) {
        this.contracts = Collections.unmodifiableSortedMap(contracts);
    }

    private static ContractBook withoutEntries() {
        SortedMap<PlayerId, PlayerContract> noEntries = new TreeMap<>();
        return new ContractBook(noEntries);
    }

    public static ContractBook of(Map<PlayerId, PlayerContract> entries) {
        Objects.requireNonNull(entries, "contract entries must not be null");
        SortedMap<PlayerId, PlayerContract> sorted = new TreeMap<>();
        for (Map.Entry<PlayerId, PlayerContract> entry : entries.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "contract entries must not contain a null key");
            Objects.requireNonNull(entry.getValue(), "contract entries must not contain a null value");
            sorted.put(entry.getKey(), entry.getValue());
        }
        return new ContractBook(sorted);
    }

    public Optional<PlayerContract> contractOf(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        PlayerContract contract = contracts.get(id);
        return Optional.ofNullable(contract);
    }

    public ContractBook with(PlayerId id, PlayerContract contract) {
        Objects.requireNonNull(id, "player id must not be null");
        Objects.requireNonNull(contract, "player contract must not be null");
        return replacing(id, contract);
    }

    public ContractBook without(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        SortedMap<PlayerId, PlayerContract> updated = new TreeMap<>(contracts);
        updated.remove(id);
        return new ContractBook(updated);
    }

    public ContractBook withRenewal(PlayerId id, AgreedRenewal renewal) {
        Objects.requireNonNull(id, "player id must not be null");
        PlayerContract current = contracts.get(id);
        if (current == null) {
            throw new IllegalArgumentException("no contract to renew for " + id);
        }
        PlayerContract renewed = current.withRenewal(renewal);
        return replacing(id, renewed);
    }

    public int payrollOf(Collection<PlayerId> playerIds) {
        Objects.requireNonNull(playerIds, "player ids must not be null");
        int payroll = 0;
        for (Map.Entry<PlayerId, PlayerContract> entry : contracts.entrySet()) {
            if (playerIds.contains(entry.getKey())) {
                payroll += entry.getValue().salaryThousands();
            }
        }
        return payroll;
    }

    public List<PlayerId> expiringWithoutRenewal(Collection<PlayerId> playerIds) {
        Objects.requireNonNull(playerIds, "player ids must not be null");
        List<PlayerId> expiring = new ArrayList<>();
        for (Map.Entry<PlayerId, PlayerContract> entry : contracts.entrySet()) {
            PlayerContract contract = entry.getValue();
            boolean ofThePlayers = playerIds.contains(entry.getKey());
            boolean isOpen = contract.isExpiring() && !contract.hasRenewal();
            if (ofThePlayers && isOpen) {
                expiring.add(entry.getKey());
            }
        }
        return expiring;
    }

    public SortedMap<PlayerId, PlayerContract> entries() {
        return contracts;
    }

    private ContractBook replacing(PlayerId id, PlayerContract contract) {
        SortedMap<PlayerId, PlayerContract> updated = new TreeMap<>(contracts);
        updated.put(id, contract);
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
