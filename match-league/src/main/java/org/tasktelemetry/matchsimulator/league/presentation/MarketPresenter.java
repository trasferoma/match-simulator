package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.DemandProfile;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.economy.ValueProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.PriceProfile;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor.PurchaseTerms;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class MarketPresenter {

    private static final String NO_TEXT = "";

    private final UserMessages messages;
    private final RoleWording roleWording;
    private final StarRater starRater;
    private final PlayerValuer valuer;
    private final TransferExecutor executor;
    private final PriceProfile priceProfile;
    private final MoneyFormatter moneyFormatter;

    public MarketPresenter(
            UserMessages leagueMessages,
            RoleWording roleWording,
            StarRater stars,
            PlayerValuer valuer,
            TransferExecutor executor,
            PriceProfile priceProfile) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.roleWording = Objects.requireNonNull(roleWording, "role wording must not be null");
        this.starRater = Objects.requireNonNull(stars, "star rater must not be null");
        this.valuer = Objects.requireNonNull(valuer, "player valuer must not be null");
        this.executor = Objects.requireNonNull(executor, "transfer executor must not be null");
        this.priceProfile = Objects.requireNonNull(priceProfile, "price profile must not be null");
        this.moneyFormatter = new MoneyFormatter(leagueMessages);
    }

    public static MarketPresenter standard(UserMessages leagueMessages, RoleWording roleWording, StarRater stars) {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        MarketProfile marketProfile = MarketProfile.defaults();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = StarScaleDeriver.standard().derive(leagueProfile);
        PriceProfile priceProfile = marketProfile.price();
        ValueProfile valueProfile = economyProfile.value();
        DemandProfile demandProfile = economyProfile.demand();
        PlayerValuer valuer = PlayerValuer.of(valueProfile, scale);
        RenewalDemandCalculator demandCalculator = RenewalDemandCalculator.of(demandProfile, valuer);
        TransferPriceRule priceRule = TransferPriceRule.of(priceProfile, valuer);
        TransferExecutor executor = TransferExecutor.of(economyProfile, demandCalculator, priceRule);
        return new MarketPresenter(leagueMessages, roleWording, stars, valuer, executor, priceProfile);
    }

    public MarketView viewOf(Season season, MarketFilterView filter) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(filter, "market filter must not be null");
        requireOpenMarket(season);
        List<String> bandLabels = describeBands();
        List<String> roleLabels = describeRoles();
        requireBandOfTheLabels(filter, bandLabels);
        Comparator<MarketOffer> byDecreasingValue = Comparator.comparingInt(MarketOffer::value).reversed();
        Comparator<MarketOffer> byValueThenId = byDecreasingValue.thenComparing(MarketOffer::id);
        List<MarketLineView> lines = offersOf(season).stream()
                .filter(offer -> matches(filter, offer))
                .sorted(byValueThenId)
                .map(this::describeLine)
                .toList();
        String title = messages.text(LeagueText.MARKET_TITLE);
        String balanceLine = describeBalance(season);
        String emptyLine = describeEmpty(lines);
        String closedLine = describeClosed(season);
        return new MarketView(title, balanceLine, bandLabels, roleLabels, filter, lines, emptyLine, closedLine);
    }

    private String describeBalance(Season season) {
        String userTeam = season.league().userTeamName();
        int balanceThousands = season.economy().account(userTeam).balanceThousands();
        String balance = moneyFormatter.formatPlayerAmount(balanceThousands);
        return messages.text(LeagueText.MARKET_BALANCE_LINE, balance);
    }

    private void requireOpenMarket(Season season) {
        boolean economyIsOpen = season.economy().isOpen();
        boolean marketIsOpen = season.market().isOpen();
        if (!economyIsOpen || !marketIsOpen) {
            throw new IllegalStateException("the market screen needs an open economy and an open market");
        }
    }

    private void requireBandOfTheLabels(MarketFilterView filter, List<String> bandLabels) {
        int bandIndex = filter.bandIndex();
        int bandCount = bandLabels.size() - 1;
        if (bandIndex >= bandCount) {
            throw new IllegalArgumentException("market filter band index must be below " + bandCount
                    + ", was " + bandIndex);
        }
    }

    private List<MarketOffer> offersOf(Season season) {
        TransferMarket market = season.market();
        Stream<MarketOffer> freeAgents = market.freeAgents().stream()
                .map(freeAgent -> describeFreeAgent(season, freeAgent));
        Stream<MarketOffer> listed = market.listings().stream()
                .map(listing -> describeListed(season, listing));
        return Stream.concat(freeAgents, listed).toList();
    }

    private MarketOffer describeFreeAgent(Season season, FreeAgent freeAgent) {
        Player player = freeAgent.player();
        PlayerId id = freeAgent.id();
        PurchaseTerms terms = executor.termsOf(season, id);
        int value = valuer.valueOf(player);
        String seriesLabel = messages.text(LeagueText.MARKET_FREE_AGENT_SERIES);
        return new MarketOffer(id, player, value, terms.priceThousands(), terms.totalThousands(), NO_TEXT,
                seriesLabel);
    }

    private MarketOffer describeListed(Season season, SaleListing listing) {
        PlayerId id = listing.id();
        Player player = season.league().playerOf(id)
                .orElseThrow(() -> new IllegalStateException(
                        "listed player " + id.value() + " is not in any roster"));
        PurchaseTerms terms = executor.termsOf(season, id);
        int value = valuer.valueOf(player);
        String saleMark = saleMarkOf(season, listing);
        String seriesLabel = seriesLabelOf(season, listing.sellerTeam());
        return new MarketOffer(id, player, value, terms.priceThousands(), terms.totalThousands(), saleMark,
                seriesLabel);
    }

    private String seriesLabelOf(Season season, String teamName) {
        LeagueGroup group = season.league().groups().stream()
                .filter(candidate -> candidate.teamNames().contains(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no group of the league has the team " + teamName));
        String division = group.division();
        return messages.text(LeagueText.DIVISION_TITLE, division);
    }

    private String saleMarkOf(Season season, SaleListing listing) {
        String userTeam = season.league().userTeamName();
        if (listing.sellerTeam().equals(userTeam)) {
            return messages.text(LeagueText.SALE_MARK);
        }
        return NO_TEXT;
    }

    private boolean matches(MarketFilterView filter, MarketOffer offer) {
        int wantedBand = filter.bandIndex();
        int priceThousands = offer.priceThousands();
        boolean inBand = wantedBand == MarketFilterView.ALL_BANDS || bandOf(priceThousands) == wantedBand;
        boolean inRole = filter.role()
                .map(role -> role == offer.player().role())
                .orElse(true);
        return inBand && inRole;
    }

    private int bandOf(int priceThousands) {
        List<Integer> bounds = priceProfile.priceBandUpperBoundsThousands();
        long boundsBelow = bounds.stream()
                .filter(bound -> priceThousands > bound)
                .count();
        return (int) boundsBelow;
    }

    private MarketLineView describeLine(MarketOffer offer) {
        Player player = offer.player();
        Role role = player.role();
        int age = player.age();
        String roleLabel = roleWording.describe(role);
        String ageLine = messages.text(LeagueText.AGE_LINE, age);
        int stars = starRater.starsOf(player);
        int playerId = offer.id().value();
        String name = player.name();
        String saleMark = offer.saleMark();
        String detailLine = messages.text(LeagueText.MARKET_DETAIL_LINE, ageLine, offer.seriesLabel());
        String priceLabel = moneyFormatter.formatPlayerAmount(offer.totalCostThousands());
        String roleSymbol = roleWording.symbolOf(role);
        return new MarketLineView(playerId, name, roleLabel, detailLine, stars, StarRater.MAX_STARS, saleMark,
                priceLabel, roleSymbol);
    }

    private List<String> describeBands() {
        List<Integer> bounds = priceProfile.priceBandUpperBoundsThousands();
        String allBands = messages.text(LeagueText.MARKET_BAND_ALL);
        int lastBand = bounds.size();
        Stream<String> bands = IntStream.rangeClosed(0, lastBand)
                .mapToObj(band -> describeBand(bounds, band));
        Stream<String> allBandsLabel = Stream.of(allBands);
        return Stream.concat(allBandsLabel, bands).toList();
    }

    private String describeBand(List<Integer> bounds, int band) {
        boolean first = band == 0;
        boolean last = band == bounds.size();
        if (first) {
            int upperBound = bounds.get(band);
            String upper = moneyFormatter.formatPlayerAmount(upperBound);
            return messages.text(LeagueText.MARKET_BAND_UP_TO, upper);
        }
        int lowerBound = bounds.get(band - 1);
        String lower = moneyFormatter.formatPlayerAmount(lowerBound);
        if (last) {
            return messages.text(LeagueText.MARKET_BAND_ABOVE, lower);
        }
        int upperBound = bounds.get(band);
        String upper = moneyFormatter.formatPlayerAmount(upperBound);
        return messages.text(LeagueText.MARKET_BAND_BETWEEN, lower, upper);
    }

    private List<String> describeRoles() {
        String allRoles = messages.text(LeagueText.MARKET_ROLE_ALL);
        Stream<String> roles = Arrays.stream(Role.values())
                .map(roleWording::describe);
        Stream<String> allRolesLabel = Stream.of(allRoles);
        return Stream.concat(allRolesLabel, roles).toList();
    }

    private String describeEmpty(List<MarketLineView> lines) {
        if (lines.isEmpty()) {
            return messages.text(LeagueText.MARKET_EMPTY_LINE);
        }
        return NO_TEXT;
    }

    private String describeClosed(Season season) {
        if (season.isOver()) {
            return messages.text(LeagueText.MARKET_CLOSED_LINE);
        }
        return NO_TEXT;
    }

    private record MarketOffer(PlayerId id, Player player, int value, int priceThousands,
            int totalCostThousands, String saleMark, String seriesLabel) {
    }
}
