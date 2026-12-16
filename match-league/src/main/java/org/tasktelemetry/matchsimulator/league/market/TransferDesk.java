package org.tasktelemetry.matchsimulator.league.market;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor.PurchaseTerms;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;

public final class TransferDesk {

    private static final int NO_AMOUNT = 0;
    private static final int NO_LISTED_ROUNDS = 0;

    private final TransferExecutor executor;
    private final RosterLimitRule rosterRule;
    private final PriceProfile priceProfile;

    private TransferDesk(TransferExecutor executor, RosterLimitRule rosterRule, PriceProfile priceProfile) {
        this.executor = executor;
        this.rosterRule = rosterRule;
        this.priceProfile = priceProfile;
    }

    public static TransferDesk of(TransferExecutor executor, RosterLimitRule rosterRule,
            PriceProfile priceProfile) {
        Objects.requireNonNull(executor, "transfer executor must not be null");
        Objects.requireNonNull(rosterRule, "roster limit rule must not be null");
        Objects.requireNonNull(priceProfile, "price profile must not be null");
        return new TransferDesk(executor, rosterRule, priceProfile);
    }

    public PurchaseQuote quoteOf(Season season, PlayerId id) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(id, "player id must not be null");
        boolean onMarket = season.market().contains(id);
        if (!onMarket) {
            PurchaseOutcome refusal = refusalOfAPlayerNotOnTheMarket(season);
            return quoteWithoutAmounts(refusal);
        }
        PurchaseTerms terms = executor.termsOf(season, id);
        Optional<PurchaseOutcome> refusal = refusalOfAMarketPlayer(season, id, terms);
        PlayerContract contract = terms.contract();
        int total = terms.totalThousands();
        return new PurchaseQuote(terms.priceThousands(), contract.salaryThousands(), contract.yearsLeft(),
                terms.remainingSalaryThousands(), total, refusal);
    }

    public PurchaseOutcome buy(Season season, PlayerId id) {
        PurchaseQuote quote = quoteOf(season, id);
        Optional<PurchaseOutcome> refusal = quote.refusal();
        if (refusal.isPresent()) {
            return refusal.get();
        }
        registerPurchase(season, id);
        return PurchaseOutcome.BOUGHT;
    }

    public ListingOutcome list(Season season, PlayerId id, int percent) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(id, "player id must not be null");
        Optional<ListingOutcome> refusal = refusalToList(season, id, percent);
        if (refusal.isPresent()) {
            return refusal.get();
        }
        registerListing(season, id, percent);
        return ListingOutcome.LISTED;
    }

    public ListingOutcome withdraw(Season season, PlayerId id) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(id, "player id must not be null");
        if (marketIsClosed(season)) {
            return ListingOutcome.MARKET_CLOSED;
        }
        if (hasNoUserMarket(season)) {
            return ListingOutcome.NO_ECONOMY;
        }
        if (!isListedByTheUser(season, id)) {
            return ListingOutcome.NOT_LISTED;
        }
        TransferMarket withoutListing = season.market().withoutListing(id);
        season.recordMarket(withoutListing);
        return ListingOutcome.WITHDRAWN;
    }

    private PurchaseQuote quoteWithoutAmounts(PurchaseOutcome refusal) {
        Optional<PurchaseOutcome> reason = Optional.of(refusal);
        return new PurchaseQuote(NO_AMOUNT, NO_AMOUNT, NO_AMOUNT, NO_AMOUNT, NO_AMOUNT, reason);
    }

    private PurchaseOutcome refusalOfAPlayerNotOnTheMarket(Season season) {
        if (marketIsClosed(season)) {
            return PurchaseOutcome.MARKET_CLOSED;
        }
        if (hasNoUserMarket(season)) {
            return PurchaseOutcome.NO_ECONOMY;
        }
        return PurchaseOutcome.NOT_ON_MARKET;
    }

    private Optional<PurchaseOutcome> refusalOfAMarketPlayer(Season season, PlayerId id, PurchaseTerms terms) {
        if (marketIsClosed(season)) {
            return Optional.of(PurchaseOutcome.MARKET_CLOSED);
        }
        if (hasNoUserMarket(season)) {
            return Optional.of(PurchaseOutcome.NO_ECONOMY);
        }
        return ownPlayerRefusalOf(season, id)
                .or(() -> rosterFullRefusalOf(season))
                .or(() -> nameTakenRefusalOf(season, terms))
                .or(() -> notEnoughMoneyRefusalOf(season, terms));
    }

    private Optional<PurchaseOutcome> ownPlayerRefusalOf(Season season, PlayerId id) {
        if (isInTheUserRoster(season, id)) {
            return Optional.of(PurchaseOutcome.OWN_PLAYER);
        }
        return Optional.empty();
    }

    private Optional<PurchaseOutcome> rosterFullRefusalOf(Season season) {
        Squad userSquad = userSquadOf(season);
        return rosterRule.entryRefusal(userSquad);
    }

    private Optional<PurchaseOutcome> nameTakenRefusalOf(Season season, PurchaseTerms terms) {
        Squad userSquad = userSquadOf(season);
        String playerName = terms.player().name();
        boolean nameTaken = userSquad.players().stream()
                .anyMatch(rosterPlayer -> rosterPlayer.name().equals(playerName));
        if (nameTaken) {
            return Optional.of(PurchaseOutcome.NAME_TAKEN);
        }
        return Optional.empty();
    }

    private Optional<PurchaseOutcome> notEnoughMoneyRefusalOf(Season season, PurchaseTerms terms) {
        String userTeam = season.league().userTeamName();
        int balance = season.economy().account(userTeam).balanceThousands();
        boolean wouldGoBelowZero = balance - terms.totalThousands() < 0;
        if (wouldGoBelowZero) {
            return Optional.of(PurchaseOutcome.NOT_ENOUGH_MONEY);
        }
        return Optional.empty();
    }

    private void registerPurchase(Season season, PlayerId id) {
        String userTeam = season.league().userTeamName();
        boolean chargeRemainingSalary = true;
        MarketChange change = executor.execute(season, id, userTeam, TransferReason.USER_PURCHASE,
                chargeRemainingSalary);
        season.recordMarketChange(change);
    }

    private Optional<ListingOutcome> refusalToList(Season season, PlayerId id, int percent) {
        if (marketIsClosed(season)) {
            return Optional.of(ListingOutcome.MARKET_CLOSED);
        }
        if (hasNoUserMarket(season)) {
            return Optional.of(ListingOutcome.NO_ECONOMY);
        }
        requireUserPlayer(season, id);
        return percentRefusalOf(percent)
                .or(() -> alreadyListedRefusalOf(season, id))
                .or(() -> rosterLimitRefusalOf(season, id));
    }

    private Optional<ListingOutcome> percentRefusalOf(int percent) {
        int minimum = priceProfile.userMinimumPercent();
        boolean withinBounds = percent >= minimum && percent <= priceProfile.userMaximumPercent();
        boolean onStep = (percent - minimum) % priceProfile.userStepPercent() == 0;
        if (withinBounds && onStep) {
            return Optional.empty();
        }
        return Optional.of(ListingOutcome.PERCENT_NOT_ALLOWED);
    }

    private Optional<ListingOutcome> alreadyListedRefusalOf(Season season, PlayerId id) {
        if (season.market().listingOf(id).isPresent()) {
            return Optional.of(ListingOutcome.ALREADY_LISTED);
        }
        return Optional.empty();
    }

    public Optional<ListingOutcome> rosterLimitRefusalOf(Season season, PlayerId id) {
        Squad userSquad = userSquadOf(season);
        List<String> leavingNames = namesLeavingWith(season, id);
        return rosterRule.exitRefusal(userSquad, leavingNames);
    }

    public Optional<Role> refusedRoleOf(Season season, PlayerId id) {
        Squad userSquad = userSquadOf(season);
        List<String> leavingNames = namesLeavingWith(season, id);
        return rosterRule.refusedRole(userSquad, leavingNames);
    }

    private List<String> namesLeavingWith(Season season, PlayerId id) {
        League league = season.league();
        String userTeam = league.userTeamName();
        Stream<PlayerId> alreadyListed = season.market().listings().stream()
                .filter(listing -> listing.sellerTeam().equals(userTeam))
                .map(SaleListing::id);
        Stream<PlayerId> candidate = Stream.of(id);
        Stream<PlayerId> leaving = Stream.concat(alreadyListed, candidate);
        return leaving
                .map(league::playerOf)
                .flatMap(Optional::stream)
                .map(Player::name)
                .toList();
    }

    private void registerListing(Season season, PlayerId id, int percent) {
        String userTeam = season.league().userTeamName();
        SaleListing listing = new SaleListing(id, userTeam, percent, NO_LISTED_ROUNDS);
        TransferMarket withListing = season.market().withListing(listing);
        season.recordMarket(withListing);
    }

    private void requireUserPlayer(Season season, PlayerId id) {
        if (!isInTheUserRoster(season, id)) {
            throw new IllegalArgumentException("player " + id.value() + " is not in the roster of the user team");
        }
    }

    private boolean isListedByTheUser(Season season, PlayerId id) {
        String userTeam = season.league().userTeamName();
        return season.market().listingOf(id)
                .filter(listing -> listing.sellerTeam().equals(userTeam))
                .isPresent();
    }

    private boolean isInTheUserRoster(Season season, PlayerId id) {
        String userTeam = season.league().userTeamName();
        return season.league().teamNameOf(id)
                .filter(holder -> holder.equals(userTeam))
                .isPresent();
    }

    private Squad userSquadOf(Season season) {
        String userTeam = season.league().userTeamName();
        return season.league().teamNamed(userTeam).squad();
    }

    private boolean marketIsClosed(Season season) {
        return season.isOver();
    }

    private boolean hasNoUserMarket(Season season) {
        boolean economyIsOpen = season.economy().isOpen();
        boolean hasUserTeam = season.league().userTeam().isPresent();
        boolean marketIsOpen = season.market().isOpen();
        return !(economyIsOpen && hasUserTeam && marketIsOpen);
    }
}
