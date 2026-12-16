package org.tasktelemetry.matchsimulator.league.market;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.league.model.PlayerId;

public final class TransferMarket {

    private static final TransferMarket NONE = closedMarket();

    private final boolean open;
    private final SortedMap<PlayerId, FreeAgent> freeAgentsById;
    private final SortedMap<PlayerId, SaleListing> listingsById;
    private final List<FreeAgent> freeAgents;
    private final List<SaleListing> listings;
    private final List<Transfer> lastTransfers;

    private TransferMarket(boolean open, SortedMap<PlayerId, FreeAgent> freeAgentsById,
            SortedMap<PlayerId, SaleListing> listingsById, List<Transfer> lastTransfers) {
        this.open = open;
        this.freeAgentsById = Collections.unmodifiableSortedMap(freeAgentsById);
        this.listingsById = Collections.unmodifiableSortedMap(listingsById);
        Collection<FreeAgent> orderedFreeAgents = freeAgentsById.values();
        Collection<SaleListing> orderedListings = listingsById.values();
        this.freeAgents = List.copyOf(orderedFreeAgents);
        this.listings = List.copyOf(orderedListings);
        this.lastTransfers = List.copyOf(lastTransfers);
    }

    private static TransferMarket closedMarket() {
        SortedMap<PlayerId, FreeAgent> noFreeAgents = new TreeMap<>();
        SortedMap<PlayerId, SaleListing> noListings = new TreeMap<>();
        List<Transfer> noTransfers = List.of();
        return new TransferMarket(false, noFreeAgents, noListings, noTransfers);
    }

    public static TransferMarket none() {
        return NONE;
    }

    public static TransferMarket of(List<FreeAgent> freeAgents, List<SaleListing> listings,
            List<Transfer> lastTransfers) {
        Objects.requireNonNull(freeAgents, "free agents must not be null");
        Objects.requireNonNull(listings, "listings must not be null");
        Objects.requireNonNull(lastTransfers, "last transfers must not be null");
        SortedMap<PlayerId, FreeAgent> freeAgentsById = new TreeMap<>();
        SortedMap<PlayerId, SaleListing> listingsById = new TreeMap<>();
        for (FreeAgent freeAgent : freeAgents) {
            requireNotOnMarket(freeAgentsById, listingsById, freeAgent.id());
            freeAgentsById.put(freeAgent.id(), freeAgent);
        }
        for (SaleListing listing : listings) {
            requireNotOnMarket(freeAgentsById, listingsById, listing.id());
            listingsById.put(listing.id(), listing);
        }
        return new TransferMarket(true, freeAgentsById, listingsById, lastTransfers);
    }

    public boolean isOpen() {
        return open;
    }

    public List<FreeAgent> freeAgents() {
        return freeAgents;
    }

    public List<SaleListing> listings() {
        return listings;
    }

    public List<Transfer> lastTransfers() {
        return lastTransfers;
    }

    public Optional<FreeAgent> freeAgentOf(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        FreeAgent freeAgent = freeAgentsById.get(id);
        return Optional.ofNullable(freeAgent);
    }

    public Optional<SaleListing> listingOf(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        SaleListing listing = listingsById.get(id);
        return Optional.ofNullable(listing);
    }

    public boolean contains(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        return freeAgentsById.containsKey(id) || listingsById.containsKey(id);
    }

    public TransferMarket withFreeAgent(FreeAgent freeAgent) {
        Objects.requireNonNull(freeAgent, "free agent must not be null");
        requireOpen();
        requireNotOnMarket(freeAgentsById, listingsById, freeAgent.id());
        SortedMap<PlayerId, FreeAgent> updated = new TreeMap<>(freeAgentsById);
        updated.put(freeAgent.id(), freeAgent);
        return new TransferMarket(true, updated, listingsById, lastTransfers);
    }

    public TransferMarket withoutFreeAgent(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        SortedMap<PlayerId, FreeAgent> updated = new TreeMap<>(freeAgentsById);
        updated.remove(id);
        return new TransferMarket(open, updated, listingsById, lastTransfers);
    }

    public TransferMarket withListing(SaleListing listing) {
        Objects.requireNonNull(listing, "listing must not be null");
        requireOpen();
        requireNotOnMarket(freeAgentsById, listingsById, listing.id());
        SortedMap<PlayerId, SaleListing> updated = new TreeMap<>(listingsById);
        updated.put(listing.id(), listing);
        return new TransferMarket(true, freeAgentsById, updated, lastTransfers);
    }

    public TransferMarket withoutListing(PlayerId id) {
        Objects.requireNonNull(id, "player id must not be null");
        SortedMap<PlayerId, SaleListing> updated = new TreeMap<>(listingsById);
        updated.remove(id);
        return new TransferMarket(open, freeAgentsById, updated, lastTransfers);
    }

    public TransferMarket withLastTransfers(List<Transfer> transfers) {
        Objects.requireNonNull(transfers, "last transfers must not be null");
        requireOpen();
        return new TransferMarket(true, freeAgentsById, listingsById, transfers);
    }

    public TransferMarket afterRound() {
        requireOpen();
        SortedMap<PlayerId, SaleListing> aged = new TreeMap<>();
        for (SaleListing listing : listings) {
            int roundsAfter = listing.listedRounds() + 1;
            SaleListing olderListing = listing.withListedRounds(roundsAfter);
            aged.put(listing.id(), olderListing);
        }
        return new TransferMarket(true, freeAgentsById, aged, lastTransfers);
    }

    private void requireOpen() {
        if (!open) {
            throw new IllegalStateException("the market of a league without economy cannot change");
        }
    }

    private static void requireNotOnMarket(SortedMap<PlayerId, FreeAgent> freeAgentsById,
            SortedMap<PlayerId, SaleListing> listingsById, PlayerId id) {
        boolean alreadyOnMarket = freeAgentsById.containsKey(id) || listingsById.containsKey(id);
        if (alreadyOnMarket) {
            throw new IllegalArgumentException("player " + id.value() + " is already on the market");
        }
    }
}
