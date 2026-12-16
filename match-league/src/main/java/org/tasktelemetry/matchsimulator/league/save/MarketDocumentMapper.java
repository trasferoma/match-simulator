package org.tasktelemetry.matchsimulator.league.save;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.FreeAgentEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ListingEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.MarketAttributesEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.MarketEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.MarketPlayerEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.TransferEntry;

final class MarketDocumentMapper {

    static final String MARKET_FIELD = "market";
    private static final String FREE_AGENTS_FIELD = MARKET_FIELD + ".freeAgents";
    private static final String LISTINGS_FIELD = MARKET_FIELD + ".listings";
    private static final String TRANSFERS_FIELD = MARKET_FIELD + ".lastTransfers";

    private final SaveFileErrors errors;
    private final int maximumListingsPerComputerClub = MarketProfile.defaults().computer().maximumListingsPerClub();

    MarketDocumentMapper(SaveFileErrors errors) {
        this.errors = Objects.requireNonNull(errors, "save file errors must not be null");
    }

    MarketEntry toEntry(Season season) {
        TransferMarket market = season.market();
        if (!market.isOpen()) {
            return null;
        }
        List<FreeAgentEntry> freeAgents = market.freeAgents().stream()
                .map(this::toFreeAgentEntry)
                .toList();
        List<ListingEntry> listings = market.listings().stream()
                .map(this::toListingEntry)
                .toList();
        List<TransferEntry> transfers = market.lastTransfers().stream()
                .map(this::toTransferEntry)
                .toList();
        return new MarketEntry(freeAgents, listings, transfers);
    }

    void restore(SeasonDocument document, Season season) {
        MarketEntry entry = document.market();
        if (entry == null) {
            return;
        }
        requireFormatWithMarket(document.formatVersion());
        requireOpenEconomy(season);
        League league = season.league();
        List<FreeAgent> freeAgents = toFreeAgents(entry, league);
        List<SaleListing> listings = toListings(entry, league);
        List<Transfer> transfers = toTransfers(entry, league);
        requireWithinTheListingLimitOfTheComputerClubs(listings, league);
        TransferMarket market = construct(MARKET_FIELD, () -> TransferMarket.of(freeAgents, listings, transfers));
        accept(MARKET_FIELD, season::recordMarket, market);
    }

    private FreeAgentEntry toFreeAgentEntry(FreeAgent freeAgent) {
        MarketPlayerEntry player = toPlayerEntry(freeAgent.player());
        return new FreeAgentEntry(freeAgent.id().value(), player, freeAgent.referenceSalaryThousands(),
                freeAgent.unsoldSeasons());
    }

    private MarketPlayerEntry toPlayerEntry(Player player) {
        DevelopmentTraits traits = player.traits();
        PlayerAttributes attributes = player.attributes();
        MarketAttributesEntry attributesEntry = new MarketAttributesEntry(attributes.passing(),
                attributes.dribbling(), attributes.shooting(), attributes.tackling(), attributes.positioning(),
                attributes.pace(), attributes.aerial(), attributes.goalkeeping(), attributes.stamina());
        return new MarketPlayerEntry(player.name(), player.role().name(), player.age(), traits.growth(),
                traits.resilience(), attributesEntry);
    }

    private ListingEntry toListingEntry(SaleListing listing) {
        return new ListingEntry(listing.id().value(), listing.sellerTeam(), listing.percent(),
                listing.listedRounds());
    }

    private TransferEntry toTransferEntry(Transfer transfer) {
        String sellerTeam = transfer.sellerTeam().orElse(null);
        String reason = transfer.reason().name();
        return new TransferEntry(transfer.id().value(), transfer.playerName(), sellerTeam, transfer.buyerTeam(),
                transfer.priceThousands(), reason);
    }

    private void requireFormatWithMarket(int formatVersion) {
        if (formatVersion < SeasonDocument.FIRST_VERSION_WITH_MARKET) {
            String detail = "the field is not part of format " + formatVersion + ", it starts from format "
                    + SeasonDocument.FIRST_VERSION_WITH_MARKET;
            throw errors.inconsistent(MARKET_FIELD, detail);
        }
    }

    private void requireOpenEconomy(Season season) {
        if (!season.economy().isOpen()) {
            throw errors.inconsistent(MARKET_FIELD, "the market needs an open economy but the file has none");
        }
    }

    private List<FreeAgent> toFreeAgents(MarketEntry entry, League league) {
        List<FreeAgentEntry> entries = requirePresent(entry.freeAgents(), FREE_AGENTS_FIELD);
        return translateEach(entries, FREE_AGENTS_FIELD, (freeAgent, field) -> toFreeAgent(freeAgent, field, league));
    }

    private List<SaleListing> toListings(MarketEntry entry, League league) {
        List<ListingEntry> entries = requirePresent(entry.listings(), LISTINGS_FIELD);
        return translateEach(entries, LISTINGS_FIELD, (listing, field) -> toListing(listing, field, league));
    }

    private List<Transfer> toTransfers(MarketEntry entry, League league) {
        List<TransferEntry> entries = requirePresent(entry.lastTransfers(), TRANSFERS_FIELD);
        return translateEach(entries, TRANSFERS_FIELD, (transfer, field) -> toTransfer(transfer, field, league));
    }

    private FreeAgent toFreeAgent(FreeAgentEntry entry, String field, League league) {
        PlayerId id = toPlayerId(entry.playerId(), field, league);
        MarketPlayerEntry playerEntry = requireMember(entry.player(), field, "player");
        Player player = toPlayer(playerEntry, field + ".player");
        Integer referenceSalary = requireMember(entry.referenceSalaryThousands(), field, "referenceSalaryThousands");
        Integer unsoldSeasons = requireMember(entry.unsoldSeasons(), field, "unsoldSeasons");
        return construct(field, () -> new FreeAgent(id, player, referenceSalary, unsoldSeasons));
    }

    private Player toPlayer(MarketPlayerEntry entry, String field) {
        String name = requireMember(entry.name(), field, "name");
        String roleText = requireMember(entry.role(), field, "role");
        Role role = toEnum(Role.class, roleText, field + ".role");
        Integer age = requireMember(entry.age(), field, "age");
        Integer growth = requireMember(entry.growth(), field, "growth");
        Integer resilience = requireMember(entry.resilience(), field, "resilience");
        MarketAttributesEntry attributesEntry = requireMember(entry.attributes(), field, "attributes");
        PlayerAttributes attributes = toAttributes(attributesEntry, field + ".attributes");
        DevelopmentTraits traits = construct(field, () -> new DevelopmentTraits(growth, resilience));
        return construct(field, () -> new Player(name, role, age, attributes, traits));
    }

    private PlayerAttributes toAttributes(MarketAttributesEntry entry, String field) {
        Integer passing = requireMember(entry.passing(), field, "passing");
        Integer dribbling = requireMember(entry.dribbling(), field, "dribbling");
        Integer shooting = requireMember(entry.shooting(), field, "shooting");
        Integer tackling = requireMember(entry.tackling(), field, "tackling");
        Integer positioning = requireMember(entry.positioning(), field, "positioning");
        Integer pace = requireMember(entry.pace(), field, "pace");
        Integer aerial = requireMember(entry.aerial(), field, "aerial");
        Integer goalkeeping = requireMember(entry.goalkeeping(), field, "goalkeeping");
        Integer stamina = requireMember(entry.stamina(), field, "stamina");
        return construct(field, () -> new PlayerAttributes(passing, dribbling, shooting, tackling, positioning,
                pace, aerial, goalkeeping, stamina));
    }

    private SaleListing toListing(ListingEntry entry, String field, League league) {
        PlayerId id = toPlayerId(entry.playerId(), field, league);
        String team = requireMember(entry.team(), field, "team");
        Integer percent = requireMember(entry.percent(), field, "percent");
        Integer listedRounds = requireMember(entry.listedRounds(), field, "listedRounds");
        return construct(field, () -> new SaleListing(id, team, percent, listedRounds));
    }

    private Transfer toTransfer(TransferEntry entry, String field, League league) {
        PlayerId id = toPlayerId(entry.playerId(), field, league);
        String player = requireMember(entry.player(), field, "player");
        Optional<String> sellerTeam = toSellerTeam(entry, field, league);
        String buyerTeam = requireTeamOfTheLeague(entry.buyerTeam(), field, "buyerTeam", league);
        Integer price = requireMember(entry.priceThousands(), field, "priceThousands");
        String reasonText = requireMember(entry.reason(), field, "reason");
        TransferReason reason = toEnum(TransferReason.class, reasonText, field + ".reason");
        return construct(field, () -> new Transfer(id, player, sellerTeam, buyerTeam, price, reason));
    }

    private Optional<String> toSellerTeam(TransferEntry entry, String field, League league) {
        if (entry.sellerTeam() == null) {
            return Optional.empty();
        }
        String sellerTeam = requireTeamOfTheLeague(entry.sellerTeam(), field, "sellerTeam", league);
        return Optional.of(sellerTeam);
    }

    private String requireTeamOfTheLeague(String teamName, String field, String member, League league) {
        String listed = requireMember(teamName, field, member);
        construct(field + "." + member, () -> league.teamNamed(listed));
        return listed;
    }

    private PlayerId toPlayerId(Integer value, String field, League league) {
        Integer listed = requireMember(value, field, "playerId");
        String idField = field + ".playerId";
        PlayerId id = construct(idField, () -> PlayerId.of(listed));
        if (id.value() >= league.nextPlayerId()) {
            String detail = "the id " + id.value() + " must be below the player id counter "
                    + league.nextPlayerId();
            throw errors.inconsistent(idField, detail);
        }
        return id;
    }

    private void requireWithinTheListingLimitOfTheComputerClubs(List<SaleListing> listings, League league) {
        Map<String, Integer> listingsByClub = new LinkedHashMap<>();
        for (SaleListing listing : listings) {
            String club = listing.sellerTeam();
            if (!isTheUserTeam(club, league)) {
                listingsByClub.merge(club, 1, Integer::sum);
            }
        }
        for (Map.Entry<String, Integer> club : listingsByClub.entrySet()) {
            requireWithinTheLimit(club.getKey(), club.getValue());
        }
    }

    private boolean isTheUserTeam(String teamName, League league) {
        Optional<String> userTeam = league.userTeam();
        return userTeam.isPresent() && userTeam.get().equals(teamName);
    }

    private void requireWithinTheLimit(String club, int listed) {
        if (listed > maximumListingsPerComputerClub) {
            String detail = "the computer club " + club + " lists " + listed + " players, at most "
                    + maximumListingsPerComputerClub + " are allowed";
            throw errors.inconsistent(LISTINGS_FIELD, detail);
        }
    }

    private <E extends Enum<E>> E toEnum(Class<E> type, String text, String field) {
        return construct(field, () -> Enum.valueOf(type, text));
    }

    private <E, T> List<T> translateEach(List<E> entries, String listField, BiFunction<E, String, T> translation) {
        List<T> translated = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = listField + "[" + index + "]";
            E listed = entries.get(index);
            E entry = requirePresent(listed, field);
            T element = translation.apply(entry, field);
            translated.add(element);
        }
        return translated;
    }

    private <T> void accept(String location, Consumer<T> recording, T value) {
        try {
            recording.accept(value);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(location, exception);
        }
    }

    private <T> T construct(String location, Supplier<T> construction) {
        try {
            return construction.get();
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(location, exception);
        }
    }

    private <T> T requireMember(T value, String field, String member) {
        return requirePresent(value, field + "." + member);
    }

    private <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw errors.missingField(field);
        }
        return value;
    }
}
