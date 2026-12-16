package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.market.Transfer;

public record MarketFlow(boolean open, int startFreeAgents, int startListings, int endFreeAgents, int endListings,
        int generated, int releasedEntered, int newListings, int exits, int nextStartSize,
        List<Transfer> inSeasonTransfers, List<Transfer> openingTransfers, List<Integer> openListingAges) {

    private static final int NONE = 0;

    public MarketFlow {
        Objects.requireNonNull(inSeasonTransfers, "in season transfers must not be null");
        Objects.requireNonNull(openingTransfers, "opening transfers must not be null");
        Objects.requireNonNull(openListingAges, "open listing ages must not be null");
        inSeasonTransfers = List.copyOf(inSeasonTransfers);
        openingTransfers = List.copyOf(openingTransfers);
        openListingAges = List.copyOf(openListingAges);
    }

    public static MarketFlow closed() {
        List<Transfer> noTransfers = List.of();
        List<Integer> noAges = List.of();
        return new MarketFlow(false, NONE, NONE, NONE, NONE, NONE, NONE, NONE, NONE, NONE, noTransfers,
                noTransfers, noAges);
    }

    public int startSize() {
        return startFreeAgents + startListings;
    }

    public int entries() {
        return generated + releasedEntered + newListings;
    }

    public int growth() {
        return nextStartSize - startSize();
    }

    public int purchases() {
        return inSeasonTransfers.size() + openingTransfers.size();
    }

    public boolean isBalanced() {
        int expectedEntries = growth() + exits + purchases();
        return entries() == expectedEntries;
    }

    public List<Transfer> transfers() {
        List<Transfer> all = new ArrayList<>(inSeasonTransfers);
        all.addAll(openingTransfers);
        return all;
    }
}
