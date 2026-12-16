package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.DemandProfile;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.economy.TermProfile;
import org.tasktelemetry.matchsimulator.league.economy.ValueProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.market.ListingOutcome;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.PriceProfile;
import org.tasktelemetry.matchsimulator.league.market.PurchaseOutcome;
import org.tasktelemetry.matchsimulator.league.market.PurchaseQuote;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.TransferDesk;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitsProfile;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class TransferPresenter {

    private static final String NO_TEXT = "";
    private static final int ONE_YEAR = 1;
    private static final int ONE_ROUND = 1;

    private final UserMessages messages;
    private final RoleWording roleWording;
    private final TransferDesk desk;
    private final TransferPriceRule priceRule;
    private final PriceProfile priceProfile;
    private final MoneyFormatter moneyFormatter;

    public TransferPresenter(
            UserMessages leagueMessages,
            RoleWording roleWording,
            TransferDesk desk,
            TransferPriceRule priceRule,
            PriceProfile priceProfile) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.roleWording = Objects.requireNonNull(roleWording, "role wording must not be null");
        this.desk = Objects.requireNonNull(desk, "transfer desk must not be null");
        this.priceRule = Objects.requireNonNull(priceRule, "transfer price rule must not be null");
        this.priceProfile = Objects.requireNonNull(priceProfile, "price profile must not be null");
        this.moneyFormatter = new MoneyFormatter(leagueMessages);
    }

    public static TransferPresenter standard(UserMessages leagueMessages, RoleWording roleWording) {
        EconomyProfile economyProfile = EconomyProfile.defaults();
        MarketProfile marketProfile = MarketProfile.defaults();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = StarScaleDeriver.standard().derive(leagueProfile);
        PriceProfile priceProfile = marketProfile.price();
        ValueProfile valueProfile = economyProfile.value();
        TermProfile termProfile = economyProfile.term();
        DemandProfile demandProfile = economyProfile.demand();
        RosterLimitsProfile rosterProfile = marketProfile.roster();
        PlayerValuer valuer = PlayerValuer.of(valueProfile, scale);
        PreferredTermRule termRule = PreferredTermRule.of(termProfile, valuer);
        RenewalDemandCalculator demandCalculator = RenewalDemandCalculator.of(demandProfile, valuer);
        TransferPriceRule priceRule = TransferPriceRule.of(priceProfile, valuer);
        TransferExecutor executor = TransferExecutor.of(economyProfile, termRule, demandCalculator, priceRule);
        RosterLimitRule rosterRule = RosterLimitRule.of(rosterProfile);
        TransferDesk desk = TransferDesk.of(executor, rosterRule, priceProfile);
        return new TransferPresenter(leagueMessages, roleWording, desk, priceRule, priceProfile);
    }

    public TransferSectionView transferOf(Season season, PlayerId id) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(id, "player id must not be null");
        if (!hasUserMarket(season) || !season.market().contains(id)) {
            return TransferSectionView.none();
        }
        PurchaseQuote quote = desk.quoteOf(season, id);
        Optional<SaleListing> listing = season.market().listingOf(id);
        int priceThousands = quote.priceThousands();
        String price = moneyFormatter.formatPlayerAmount(priceThousands);
        String priceLine = messages.text(LeagueText.MARKET_PRICE_LINE, price);
        String sellerLine = describeSeller(listing);
        String listedLine = listing
                .map(this::describeListedRounds)
                .orElse(NO_TEXT);
        String contractLine = describeContract(quote);
        int remainingSalary = quote.remainingSalaryThousands();
        String salaryNow = moneyFormatter.formatPlayerAmount(remainingSalary);
        String salaryNowLine = messages.text(LeagueText.MARKET_SALARY_NOW_LINE, salaryNow);
        int totalThousands = quote.totalThousands();
        String total = moneyFormatter.formatPlayerAmount(totalThousands);
        String totalLine = messages.text(LeagueText.MARKET_TOTAL_LINE, total);
        boolean purchaseOffered = quote.refusal().isEmpty();
        String purchaseLabel = describePurchaseLabel(purchaseOffered);
        String refusalLine = quote.refusal()
                .map(this::describePurchaseOutcome)
                .orElse(NO_TEXT);
        return new TransferSectionView(priceLine, sellerLine, listedLine, contractLine, salaryNowLine, totalLine,
                purchaseOffered, purchaseLabel, refusalLine);
    }

    public SaleSectionView saleOf(Season season, PlayerId id) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(id, "player id must not be null");
        if (!hasUserMarket(season)) {
            return SaleSectionView.none();
        }
        Player player = userPlayerOf(season, id);
        Optional<SaleListing> listing = userListingOf(season, id);
        if (season.isOver()) {
            return closedSale(player, listing);
        }
        if (listing.isPresent()) {
            SaleListing listed = listing.get();
            return listedSale(player, listed);
        }
        return unlistedSale(season, player, id);
    }

    public String saleMarkOf(Season season, PlayerId id) {
        Optional<SaleListing> listing = userListingOf(season, id);
        if (listing.isPresent()) {
            return messages.text(LeagueText.SALE_MARK);
        }
        return NO_TEXT;
    }

    public String buy(Season season, PlayerId id) {
        PurchaseOutcome outcome = desk.buy(season, id);
        return describePurchaseOutcome(outcome);
    }

    public String list(Season season, PlayerId id, int percent) {
        ListingOutcome outcome = desk.list(season, id, percent);
        return describeListingOutcome(season, id, outcome);
    }

    public String withdraw(Season season, PlayerId id) {
        ListingOutcome outcome = desk.withdraw(season, id);
        return describeListingOutcome(season, id, outcome);
    }

    private SaleSectionView closedSale(Player player, Optional<SaleListing> listing) {
        String refusalLine = messages.text(ListingOutcome.MARKET_CLOSED);
        String listedLine = listing
                .map(found -> describeListing(player, found))
                .orElse(NO_TEXT);
        boolean listed = listing.isPresent();
        List<SaleOptionView> noOptions = noOptions();
        return new SaleSectionView(false, noOptions, refusalLine, listed, listedLine, NO_TEXT);
    }

    private SaleSectionView listedSale(Player player, SaleListing listing) {
        String listedLine = describeListing(player, listing);
        List<SaleOptionView> noOptions = noOptions();
        String withdrawLabel = messages.text(LeagueText.SALE_WITHDRAW_BUTTON);
        return new SaleSectionView(false, noOptions, NO_TEXT, true, listedLine, withdrawLabel);
    }

    private SaleSectionView unlistedSale(Season season, Player player, PlayerId id) {
        Optional<ListingOutcome> refusal = desk.rosterLimitRefusalOf(season, id);
        if (refusal.isPresent()) {
            ListingOutcome refused = refusal.get();
            String refusalLine = describeListingOutcome(season, id, refused);
            List<SaleOptionView> noOptions = noOptions();
            return new SaleSectionView(false, noOptions, refusalLine, false, NO_TEXT, NO_TEXT);
        }
        List<SaleOptionView> options = optionsOf(player);
        return new SaleSectionView(true, options, NO_TEXT, false, NO_TEXT, NO_TEXT);
    }

    private List<SaleOptionView> noOptions() {
        return List.of();
    }

    private List<SaleOptionView> optionsOf(Player player) {
        int minimum = priceProfile.userMinimumPercent();
        int step = priceProfile.userStepPercent();
        int steps = (priceProfile.userMaximumPercent() - minimum) / step;
        return IntStream.rangeClosed(0, steps)
                .map(offset -> minimum + (steps - offset) * step)
                .mapToObj(percent -> describeOption(player, percent))
                .toList();
    }

    private SaleOptionView describeOption(Player player, int percent) {
        int priceThousands = priceRule.priceOf(player, percent);
        String price = moneyFormatter.formatPlayerAmount(priceThousands);
        String label = messages.text(LeagueText.SALE_OPTION_LINE, percent, price);
        return new SaleOptionView(percent, label);
    }

    private String describeListing(Player player, SaleListing listing) {
        int percent = listing.percent();
        int rounds = listing.listedRounds();
        int priceThousands = priceRule.priceOf(player, percent);
        String price = moneyFormatter.formatPlayerAmount(priceThousands);
        if (rounds == ONE_ROUND) {
            return messages.text(LeagueText.SALE_LISTED_LINE_ONE_ROUND, price, percent);
        }
        return messages.text(LeagueText.SALE_LISTED_LINE_MANY_ROUNDS, price, percent, rounds);
    }

    private String describeSeller(Optional<SaleListing> listing) {
        return listing
                .map(this::describeSellerOf)
                .orElseGet(() -> messages.text(LeagueText.MARKET_FREE_AGENT));
    }

    private String describeSellerOf(SaleListing listing) {
        String sellerTeam = listing.sellerTeam();
        return messages.text(LeagueText.MARKET_SELLER_LINE, sellerTeam);
    }

    private String describeListedRounds(SaleListing listing) {
        int rounds = listing.listedRounds();
        if (rounds == ONE_ROUND) {
            return messages.text(LeagueText.MARKET_LISTED_LINE_ONE_ROUND);
        }
        return messages.text(LeagueText.MARKET_LISTED_LINE_MANY_ROUNDS, rounds);
    }

    private String describeContract(PurchaseQuote quote) {
        int salaryThousands = quote.salaryThousands();
        String salary = moneyFormatter.formatPlayerAmount(salaryThousands);
        int years = quote.years();
        if (years == ONE_YEAR) {
            return messages.text(LeagueText.MARKET_CONTRACT_LINE_ONE_YEAR, salary);
        }
        return messages.text(LeagueText.MARKET_CONTRACT_LINE_MANY_YEARS, salary, years);
    }

    private String describePurchaseLabel(boolean purchaseOffered) {
        if (purchaseOffered) {
            return messages.text(LeagueText.MARKET_BUY_BUTTON);
        }
        return NO_TEXT;
    }

    private String describePurchaseOutcome(PurchaseOutcome outcome) {
        return messages.text(outcome);
    }

    private String describeListingOutcome(Season season, PlayerId id, ListingOutcome outcome) {
        if (outcome != ListingOutcome.BELOW_ROLE_MINIMUM) {
            return messages.text(outcome);
        }
        Optional<Role> refusedRole = desk.refusedRoleOf(season, id);
        String roleLabel = refusedRole
                .map(roleWording::describe)
                .orElse(NO_TEXT);
        return messages.text(outcome, roleLabel);
    }

    private Optional<SaleListing> userListingOf(Season season, PlayerId id) {
        String userTeam = season.league().userTeamName();
        return season.market().listingOf(id)
                .filter(listing -> listing.sellerTeam().equals(userTeam));
    }

    private Player userPlayerOf(Season season, PlayerId id) {
        String userTeam = season.league().userTeamName();
        return season.league().teamNamed(userTeam).playerOf(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "player " + id.value() + " is not in the roster of the user team"));
    }

    private boolean hasUserMarket(Season season) {
        boolean economyIsOpen = season.economy().isOpen();
        boolean marketIsOpen = season.market().isOpen();
        return economyIsOpen && marketIsOpen;
    }
}
