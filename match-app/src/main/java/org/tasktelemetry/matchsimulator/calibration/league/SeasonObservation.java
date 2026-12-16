package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.market.Transfer;

public record SeasonObservation(Map<String, Integer> openingBalances, int startFreeAgents, int startListings,
        int newListings, List<ChargedTransfer> transfers, Map<String, ClubRosterFigures> rosters) {

    public List<Transfer> inSeasonTransfers() {
        return transfers.stream()
                .map(ChargedTransfer::transfer)
                .toList();
    }

    public SeasonObservation {
        Objects.requireNonNull(openingBalances, "opening balances must not be null");
        Objects.requireNonNull(transfers, "transfers must not be null");
        Objects.requireNonNull(rosters, "rosters must not be null");
        Map<String, Integer> balancesCopy = new LinkedHashMap<>(openingBalances);
        Map<String, ClubRosterFigures> rostersCopy = new LinkedHashMap<>(rosters);
        openingBalances = Collections.unmodifiableMap(balancesCopy);
        transfers = List.copyOf(transfers);
        rosters = Collections.unmodifiableMap(rostersCopy);
    }
}
