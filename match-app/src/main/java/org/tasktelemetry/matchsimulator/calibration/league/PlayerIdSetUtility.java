package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

final class PlayerIdSetUtility {

    private PlayerIdSetUtility() {
    }

    static Set<PlayerId> ofFreeAgents(TransferMarket market) {
        List<FreeAgent> freeAgents = market.freeAgents();
        return freeAgents.stream()
                .map(FreeAgent::id)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    static Set<PlayerId> ofListings(TransferMarket market) {
        List<SaleListing> listings = market.listings();
        return listings.stream()
                .map(SaleListing::id)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    static Set<PlayerId> ofAll(TransferMarket market) {
        Set<PlayerId> freeAgents = ofFreeAgents(market);
        Set<PlayerId> listed = ofListings(market);
        return union(freeAgents, listed);
    }

    static Set<PlayerId> ofTransfers(List<Transfer> transfers) {
        return transfers.stream()
                .map(Transfer::id)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    static Set<PlayerId> union(Set<PlayerId> first, Set<PlayerId> second) {
        Set<PlayerId> result = new TreeSet<>(first);
        result.addAll(second);
        return result;
    }

    static Set<PlayerId> difference(Set<PlayerId> first, Set<PlayerId> second) {
        Set<PlayerId> result = new TreeSet<>(first);
        result.removeAll(second);
        return result;
    }

    static Set<PlayerId> intersection(Set<PlayerId> first, Set<PlayerId> second) {
        Set<PlayerId> result = new TreeSet<>(first);
        result.retainAll(second);
        return result;
    }
}
