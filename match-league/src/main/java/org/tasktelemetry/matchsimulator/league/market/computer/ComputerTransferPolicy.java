package org.tasktelemetry.matchsimulator.league.market.computer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor.PurchaseTerms;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;

public final class ComputerTransferPolicy {

    private static final List<Role> SELLING_ORDER = List.of(Role.FORWARD, Role.MIDFIELDER, Role.DEFENDER,
            Role.GOALKEEPER);
    private static final double PERCENT_DIVISOR = 100;
    private static final int NO_REPLACEMENT_SALARY = 0;
    private static final int NEW_LISTING_ROUNDS = 0;
    private static final Predicate<PricedOffer> ANY_PRICE = offer -> true;

    private final ComputerMarketProfile profile;
    private final PlayerValuer valuer;
    private final TransferPriceRule priceRule;
    private final RosterLimitRule rosterRule;
    private final StarRater starRater;
    private final TransferExecutor executor;

    private ComputerTransferPolicy(ComputerMarketProfile profile, PlayerValuer valuer, TransferPriceRule priceRule,
            RosterLimitRule rosterRule, StarRater starRater, TransferExecutor executor) {
        this.profile = profile;
        this.valuer = valuer;
        this.priceRule = priceRule;
        this.rosterRule = rosterRule;
        this.starRater = starRater;
        this.executor = executor;
    }

    public static ComputerTransferPolicy of(MarketProfile profile, PlayerValuer valuer,
            TransferPriceRule priceRule, RosterLimitRule rosterRule, StarRater starRater,
            TransferExecutor executor) {
        Objects.requireNonNull(profile, "market profile must not be null");
        Objects.requireNonNull(valuer, "player valuer must not be null");
        Objects.requireNonNull(priceRule, "transfer price rule must not be null");
        Objects.requireNonNull(rosterRule, "roster limit rule must not be null");
        Objects.requireNonNull(starRater, "star rater must not be null");
        Objects.requireNonNull(executor, "transfer executor must not be null");
        return new ComputerTransferPolicy(profile.computer(), valuer, priceRule, rosterRule, starRater, executor);
    }

    public Optional<ComputerMove> moveOf(Season season, String team) {
        requireSeasonAndTeam(season, team);
        return decideMove(season, team, Moment.DURING_SEASON);
    }

    public Optional<ComputerMove> openingMoveOf(Season season, String team) {
        requireSeasonAndTeam(season, team);
        return decideMove(season, team, Moment.SEASON_OPENING);
    }

    public Optional<ComputerMove> minimumMoveOf(Season season, String team) {
        requireSeasonAndTeam(season, team);
        Squad squad = squadOf(season, team);
        Budget budget = budgetOf(season, team, Moment.DURING_SEASON);
        return minimumMove(season, team, squad, budget);
    }

    public Optional<ComputerMove> bargainMoveOf(Season season, String team, Collection<PlayerId> newBargains) {
        requireSeasonAndTeam(season, team);
        Objects.requireNonNull(newBargains, "new bargains must not be null");
        Squad squad = squadOf(season, team);
        boolean isShopping = !rosterRule.isBelowMinimum(squad) && !rosterRule.isAtMaximum(squad);
        if (!isShopping) {
            return Optional.empty();
        }
        Budget budget = budgetOf(season, team, Moment.DURING_SEASON);
        List<IdentifiedPlayer> newOffers = offersOf(season, team).stream()
                .filter(offer -> newBargains.contains(offer.id()))
                .toList();
        return bargainAmong(season, team, squad, budget, newOffers);
    }

    public List<PlayerId> newBargainsOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        return season.market().listings().stream()
                .filter(listing -> listing.listedRounds() == NEW_LISTING_ROUNDS)
                .filter(listing -> isBargainListing(season, listing))
                .map(SaleListing::id)
                .toList();
    }

    public boolean isListingAllowed(Season season, String team, PlayerId id) {
        requireSeasonAndTeam(season, team);
        Objects.requireNonNull(id, "player id must not be null");
        return canBeListed(season, team, id);
    }

    private boolean canBeListed(Season season, String team, PlayerId id) {
        boolean isInTheRoster = season.league().teamNameOf(id).filter(team::equals).isPresent();
        if (!isInTheRoster || season.market().contains(id)) {
            return false;
        }
        Squad squad = squadOf(season, team);
        List<String> leavingNames = namesLeavingWith(season, team, id);
        return rosterRule.exitRefusal(squad, leavingNames).isEmpty();
    }

    private Optional<ComputerMove> decideMove(Season season, String team, Moment moment) {
        Squad squad = squadOf(season, team);
        Budget budget = budgetOf(season, team, moment);
        if (rosterRule.isBelowMinimum(squad)) {
            return minimumMove(season, team, squad, budget);
        }
        if (rosterRule.isAtMaximum(squad)) {
            return saleMove(season, team, squad, budget);
        }
        return reinforcementMove(season, team, squad, budget)
                .or(() -> bargainMove(season, team, squad, budget))
                .or(() -> saleMove(season, team, squad, budget));
    }

    private Optional<ComputerMove> minimumMove(Season season, String team, Squad squad, Budget budget) {
        Optional<Role> roleToRestore = rosterRule.roleToRestore(squad);
        if (roleToRestore.isEmpty()) {
            return Optional.empty();
        }
        List<IdentifiedPlayer> offers = offersOf(season, team).stream()
                .filter(offer -> offer.player().role() == roleToRestore.get())
                .toList();
        return cheapestAffordable(season, squad, budget, offers, ANY_PRICE)
                .map(offer -> new ComputerMove(team, ComputerMove.Kind.BUY_TO_MINIMUM, offer.id()));
    }

    private Optional<ComputerMove> reinforcementMove(Season season, String team, Squad squad, Budget budget) {
        Player weakestStarter = weakestStarterOf(squad);
        int weakestStars = starRater.starsOf(weakestStarter);
        List<IdentifiedPlayer> candidates = offersOf(season, team).stream()
                .filter(offer -> isStrongerInTheSameRole(offer.player(), weakestStarter, weakestStars))
                .toList();
        List<PricedOffer> affordable = affordableAmong(season, squad, budget, candidates);
        Comparator<PricedOffer> strongestYoungestLowestId = strongestYoungestLowestId();
        return affordable.stream()
                .min(strongestYoungestLowestId)
                .map(offer -> new ComputerMove(team, ComputerMove.Kind.BUY_REINFORCEMENT, offer.id()));
    }

    private Optional<ComputerMove> bargainMove(Season season, String team, Squad squad, Budget budget) {
        List<IdentifiedPlayer> offers = offersOf(season, team);
        return bargainAmong(season, team, squad, budget, offers);
    }

    private Optional<ComputerMove> bargainAmong(Season season, String team, Squad squad, Budget budget,
            List<IdentifiedPlayer> offers) {
        List<Role> rolesUnderTarget = rosterRule.rolesUnderTarget(squad);
        List<IdentifiedPlayer> inRolesWithAHole = offers.stream()
                .filter(offer -> rolesUnderTarget.contains(offer.player().role()))
                .toList();
        return cheapestAffordable(season, squad, budget, inRolesWithAHole, this::isBargain)
                .map(offer -> new ComputerMove(team, ComputerMove.Kind.BUY_BARGAIN, offer.id()));
    }

    private Optional<ComputerMove> saleMove(Season season, String team, Squad squad, Budget budget) {
        boolean mustSell = rosterRule.isAtMaximum(squad) || budget.isBelowReserve();
        boolean canListMore = listingsOf(season, team).size() < profile.maximumListingsPerClub();
        if (!mustSell || !canListMore) {
            return Optional.empty();
        }
        return leastUsefulPlayerOf(season, team, squad)
                .filter(candidate -> canBeListed(season, team, candidate.id()))
                .map(candidate -> new ComputerMove(team, ComputerMove.Kind.LIST_FOR_SALE, candidate.id()));
    }

    private Optional<IdentifiedPlayer> leastUsefulPlayerOf(Season season, String team, Squad squad) {
        Optional<Role> roleWithTheLargestSurplus = roleWithTheLargestSurplusOf(squad);
        if (roleWithTheLargestSurplus.isEmpty()) {
            return Optional.empty();
        }
        TransferMarket market = season.market();
        Comparator<IdentifiedPlayer> leastUsefulFirst = leastUsefulFirst();
        return rosterOf(season, team).stream()
                .filter(member -> member.player().role() == roleWithTheLargestSurplus.get())
                .filter(member -> !market.contains(member.id()))
                .min(leastUsefulFirst);
    }

    private Optional<Role> roleWithTheLargestSurplusOf(Squad squad) {
        Comparator<Role> bySurplus = Comparator.comparingInt(role -> rosterRule.surplusOverTarget(squad, role));
        Comparator<Role> bySellingOrder = Comparator.comparingInt(SELLING_ORDER::indexOf);
        Comparator<Role> earlierInTheSellingOrder = bySellingOrder.reversed();
        Comparator<Role> bySurplusThenSellingOrder = bySurplus.thenComparing(earlierInTheSellingOrder);
        return SELLING_ORDER.stream()
                .filter(role -> rosterRule.surplusOverTarget(squad, role) > 0)
                .max(bySurplusThenSellingOrder);
    }

    private Optional<PricedOffer> cheapestAffordable(Season season, Squad squad, Budget budget,
            List<IdentifiedPlayer> offers, Predicate<PricedOffer> priceRequirement) {
        List<PricedOffer> affordable = affordableAmong(season, squad, budget, offers);
        Comparator<PricedOffer> cheapestFirst = cheapestFirst();
        return affordable.stream()
                .filter(priceRequirement)
                .min(cheapestFirst);
    }

    private List<PricedOffer> affordableAmong(Season season, Squad squad, Budget budget,
            List<IdentifiedPlayer> offers) {
        List<String> rosterNames = squad.players().stream()
                .map(Player::name)
                .toList();
        return offers.stream()
                .filter(offer -> !rosterNames.contains(offer.player().name()))
                .map(offer -> pricedOf(season, offer))
                .filter(offer -> isAffordable(budget, squad, offer))
                .toList();
    }

    private PricedOffer pricedOf(Season season, IdentifiedPlayer offer) {
        PurchaseTerms terms = executor.termsOf(season, offer.id());
        int salary = terms.contract().salaryThousands();
        return new PricedOffer(offer.id(), offer.player(), terms.priceThousands(), salary);
    }

    private boolean isAffordable(Budget budget, Squad squad, PricedOffer offer) {
        int replacementsNeeded = replacementsNeededWith(squad, offer.player());
        int replacementsCost = replacementsNeeded * budget.replacementSalaryThousands();
        int outlay = offer.priceThousands() + offer.salaryThousands() + replacementsCost;
        return budget.canAfford(outlay);
    }

    private int replacementsNeededWith(Squad squad, Player arriving) {
        List<Player> players = new ArrayList<>(squad.players());
        players.add(arriving);
        Squad withArrival = new Squad(squad.name(), squad.coach(), players);
        return rosterRule.replacementsNeeded(withArrival);
    }

    private boolean isBargain(PricedOffer offer) {
        return priceRule.isBargain(offer.player(), offer.priceThousands());
    }

    private boolean isBargainListing(Season season, SaleListing listing) {
        Player player = listedPlayerOf(season, listing);
        int price = priceRule.priceOf(player, listing.percent());
        return priceRule.isBargain(player, price);
    }

    private boolean isStrongerInTheSameRole(Player candidate, Player weakestStarter, int weakestStars) {
        boolean sameRole = candidate.role() == weakestStarter.role();
        return sameRole && starRater.starsOf(candidate) > weakestStars;
    }

    private Player weakestStarterOf(Squad squad) {
        List<Player> starters = startersOf(squad);
        Comparator<Player> weakestFirst = weakestFirst();
        return starters.stream()
                .min(weakestFirst)
                .orElseThrow();
    }

    private List<Player> startersOf(Squad squad) {
        List<Player> starters = new ArrayList<>();
        Comparator<Player> strongestFirst = strongestPlayerFirst();
        for (Role role : Role.values()) {
            int startersOfRole = profile.startersByRole().get(role);
            List<Player> bestOfRole = squad.players().stream()
                    .filter(player -> player.role() == role)
                    .sorted(strongestFirst)
                    .limit(startersOfRole)
                    .toList();
            starters.addAll(bestOfRole);
        }
        return starters;
    }

    private Budget budgetOf(Season season, String team, Moment moment) {
        LeagueEconomy economy = season.economy();
        int balance = economy.account(team).balanceThousands();
        List<PlayerId> rosterIds = season.league().teamNamed(team).playerIds();
        int payroll = economy.contracts().payrollOf(rosterIds);
        int reserve = reserveOf(payroll);
        int replacementSalary = replacementSalaryOf(season, team);
        int balanceNetOfPayroll = balance - payroll;
        Budget duringSeason = new Budget(balance, reserve, NO_REPLACEMENT_SALARY);
        Budget atSeasonOpening = new Budget(balanceNetOfPayroll, reserve, replacementSalary);
        return switch (moment) {
            case DURING_SEASON -> duringSeason;
            case SEASON_OPENING -> atSeasonOpening;
        };
    }

    private int reserveOf(int payroll) {
        double reserve = payroll * profile.reservePercentOfPayroll() / PERCENT_DIVISOR;
        long rounded = Math.round(reserve);
        return Math.toIntExact(rounded);
    }

    private int replacementSalaryOf(Season season, String team) {
        List<LeagueGroup> groups = season.league().groups();
        List<String> divisions = groups.stream()
                .map(LeagueGroup::division)
                .distinct()
                .toList();
        String teamDivision = groups.stream()
                .filter(group -> group.teamNames().contains(team))
                .map(LeagueGroup::division)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + team));
        int seriesRank = divisions.indexOf(teamDivision) + 1;
        List<Integer> salaryBySeries = profile.replacementSalaryThousandsBySeries();
        int lastRank = salaryBySeries.size();
        int index = Math.min(seriesRank, lastRank) - 1;
        return salaryBySeries.get(index);
    }

    private List<IdentifiedPlayer> offersOf(Season season, String team) {
        TransferMarket market = season.market();
        Stream<IdentifiedPlayer> freeAgents = market.freeAgents().stream()
                .map(agent -> new IdentifiedPlayer(agent.id(), agent.player()));
        Stream<IdentifiedPlayer> listed = market.listings().stream()
                .filter(listing -> !listing.sellerTeam().equals(team))
                .map(listing -> identifiedListing(season, listing));
        return Stream.concat(freeAgents, listed)
                .toList();
    }

    private IdentifiedPlayer identifiedListing(Season season, SaleListing listing) {
        Player player = listedPlayerOf(season, listing);
        return new IdentifiedPlayer(listing.id(), player);
    }

    private Player listedPlayerOf(Season season, SaleListing listing) {
        return season.league().playerOf(listing.id())
                .orElseThrow(() -> new IllegalStateException(
                        "listed player " + listing.id().value() + " is not in a roster"));
    }

    private List<IdentifiedPlayer> rosterOf(Season season, String team) {
        LeagueTeam leagueTeam = season.league().teamNamed(team);
        List<Player> players = leagueTeam.squad().players();
        List<PlayerId> ids = leagueTeam.playerIds();
        List<IdentifiedPlayer> roster = new ArrayList<>();
        for (int position = 0; position < players.size(); position++) {
            PlayerId id = ids.get(position);
            Player player = players.get(position);
            IdentifiedPlayer member = new IdentifiedPlayer(id, player);
            roster.add(member);
        }
        return roster;
    }

    private List<SaleListing> listingsOf(Season season, String team) {
        return season.market().listings().stream()
                .filter(listing -> listing.sellerTeam().equals(team))
                .toList();
    }

    private List<String> namesLeavingWith(Season season, String team, PlayerId id) {
        League league = season.league();
        Stream<PlayerId> alreadyListed = listingsOf(season, team).stream()
                .map(SaleListing::id);
        Stream<PlayerId> candidate = Stream.of(id);
        return Stream.concat(alreadyListed, candidate)
                .map(league::playerOf)
                .flatMap(Optional::stream)
                .map(Player::name)
                .toList();
    }

    private Squad squadOf(Season season, String team) {
        return season.league().teamNamed(team).squad();
    }

    private Comparator<PricedOffer> cheapestFirst() {
        Comparator<PricedOffer> byPriceToValue = this::compareByPriceToValue;
        Comparator<PricedOffer> strongestFirst = strongestFirst();
        return byPriceToValue
                .thenComparing(strongestFirst)
                .thenComparing(PricedOffer::id);
    }

    private int compareByPriceToValue(PricedOffer first, PricedOffer second) {
        long firstValue = valuer.valueOf(first.player());
        long secondValue = valuer.valueOf(second.player());
        long firstScaledPrice = first.priceThousands() * secondValue;
        long secondScaledPrice = second.priceThousands() * firstValue;
        return Long.compare(firstScaledPrice, secondScaledPrice);
    }

    private Comparator<PricedOffer> strongestFirst() {
        Comparator<PricedOffer> byRating = Comparator.comparingDouble(this::ratingOf);
        return byRating.reversed();
    }

    private double ratingOf(PricedOffer offer) {
        return starRater.ratingOf(offer.player());
    }

    private int starsOf(IdentifiedPlayer member) {
        return starRater.starsOf(member.player());
    }

    private Comparator<PricedOffer> strongestYoungestLowestId() {
        Comparator<PricedOffer> byAge = Comparator.comparingInt(offer -> offer.player().age());
        Comparator<PricedOffer> strongestFirst = strongestFirst();
        return strongestFirst
                .thenComparing(byAge)
                .thenComparing(PricedOffer::id);
    }

    private Comparator<Player> weakestFirst() {
        Comparator<Player> byStars = Comparator.comparingInt(starRater::starsOf);
        Comparator<Player> byRating = Comparator.comparingDouble(starRater::ratingOf);
        Comparator<Player> byRole = Comparator.comparing(Player::role);
        return byStars
                .thenComparing(byRating)
                .thenComparing(byRole)
                .thenComparing(Player::name);
    }

    private Comparator<Player> strongestPlayerFirst() {
        Comparator<Player> byRating = Comparator.comparingDouble(starRater::ratingOf);
        return byRating.reversed()
                .thenComparing(Player::name);
    }

    private Comparator<IdentifiedPlayer> leastUsefulFirst() {
        Comparator<IdentifiedPlayer> byStars = Comparator.comparingInt(this::starsOf);
        Comparator<IdentifiedPlayer> byAge = Comparator.comparingInt(member -> member.player().age());
        Comparator<IdentifiedPlayer> byId = Comparator.comparing(IdentifiedPlayer::id);
        Comparator<IdentifiedPlayer> oldestFirst = byAge.reversed();
        Comparator<IdentifiedPlayer> highestIdFirst = byId.reversed();
        return byStars
                .thenComparing(oldestFirst)
                .thenComparing(highestIdFirst);
    }

    private static void requireSeasonAndTeam(Season season, String team) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(team, "team must not be null");
    }

    private enum Moment {
        DURING_SEASON,
        SEASON_OPENING
    }

    private record Budget(int balanceThousands, int reserveThousands, int replacementSalaryThousands) {

        boolean isBelowReserve() {
            return balanceThousands < reserveThousands;
        }

        boolean canAfford(int outlayThousands) {
            return balanceThousands - outlayThousands >= reserveThousands;
        }
    }

    private record IdentifiedPlayer(PlayerId id, Player player) {
    }

    private record PricedOffer(PlayerId id, Player player, int priceThousands, int salaryThousands) {
    }
}
