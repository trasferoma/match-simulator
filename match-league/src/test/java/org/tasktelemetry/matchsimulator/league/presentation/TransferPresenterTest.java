package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.SquadGenerator;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.PurchaseQuote;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.TransferDesk;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class TransferPresenterTest {

    private static final long LEAGUE_SEED = 77L;
    private static final int RICH_BALANCE = 1_000_000_000;
    private static final int EMPTY_BALANCE = 0;
    private static final int FULL_PERCENT = 100;
    private static final int LOWEST_PERCENT = 30;
    private static final int SIXTY_PERCENT = 60;
    private static final int OFF_STEP_PERCENT = 35;
    private static final int NEW_LISTING = 0;
    private static final int THREE_ROUNDS = 3;

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final RoleWording roleWording = new RoleWording(UserMessages.italian());
    private final TransferPresenter presenter = TransferPresenter.standard(messages, roleWording);
    private final MoneyFormatter money = new MoneyFormatter(messages);
    private final StarScale scale = StarScaleDeriver.standard().derive(LeagueProfile.defaults());
    private final EconomyProfile economyProfile = EconomyProfile.defaults();
    private final MarketProfile marketProfile = MarketProfile.defaults();
    private final PlayerValuer valuer = PlayerValuer.of(economyProfile.value(), scale);
    private final TransferPriceRule priceRule = TransferPriceRule.of(marketProfile.price(), valuer);
    private final RosterLimitRule rosterRule = RosterLimitRule.of(marketProfile.roster());
    private final TransferExecutor executor = standardExecutor();
    private final TransferDesk desk = TransferDesk.of(executor, rosterRule, marketProfile.price());
    private final FirstSeasonStarter starter = FirstSeasonStarter.standard();

    @Test
    void aFreeAgentShowsPriceSellerContractAndCostsWithTheirUnits() {
        Season season = seasonWithRichUser();
        FreeAgent agent = season.market().freeAgents().getFirst();
        PurchaseQuote quote = desk.quoteOf(season, agent.id());

        TransferSectionView section = presenter.transferOf(season, agent.id());

        assertThat(section.priceLine()).isEqualTo("Prezzo: " + money.formatPlayerAmount(quote.priceThousands()));
        assertThat(section.sellerLine()).isEqualTo("svincolato");
        assertThat(section.listedLine()).isEmpty();
        assertThat(section.contractLine()).startsWith("Contratto: " + money.formatPlayerAmount(quote.salaryThousands()));
        assertThat(section.salaryNowLine())
                .isEqualTo("Stipendio delle giornate rimaste: " + money.formatPlayerAmount(quote.remainingSalaryThousands()));
        assertThat(section.totalLine()).isEqualTo("Costo totale: " + money.formatPlayerAmount(quote.totalThousands()));
        assertThat(section.purchaseOffered()).isTrue();
        assertThat(section.purchaseLabel()).isEqualTo("Compra");
        assertThat(section.refusalLine()).isEmpty();
    }

    @Test
    void aOneYearContractIsWrittenAsUntilTheEndOfTheSeason() {
        Season season = seasonWithRichUser();
        Optional<FreeAgent> agent = freeAgentWhere(season, quote -> quote.years() == 1);
        assertThat(agent).isPresent();
        PurchaseQuote quote = desk.quoteOf(season, agent.get().id());

        TransferSectionView section = presenter.transferOf(season, agent.get().id());

        assertThat(section.contractLine())
                .isEqualTo("Contratto: " + money.formatPlayerAmount(quote.salaryThousands()) + " l'anno, fino a fine stagione");
    }

    @Test
    void aLongerContractIsWrittenWithItsYears() {
        Season season = seasonWithRichUser();
        Optional<FreeAgent> agent = freeAgentWhere(season, quote -> quote.years() > 1);
        assertThat(agent).isPresent();
        PurchaseQuote quote = desk.quoteOf(season, agent.get().id());

        TransferSectionView section = presenter.transferOf(season, agent.get().id());

        assertThat(section.contractLine()).isEqualTo("Contratto: " + money.formatPlayerAmount(quote.salaryThousands())
                + " l'anno per " + quote.years() + " anni");
    }

    @Test
    void withoutEnoughMoneyThePurchaseIsNotOfferedAndTheReasonIsWritten() {
        Season season = seasonWithRichUser();
        forceUserBalance(season, EMPTY_BALANCE);
        FreeAgent agent = season.market().freeAgents().getFirst();

        TransferSectionView section = presenter.transferOf(season, agent.id());

        assertThat(section.purchaseOffered()).isFalse();
        assertThat(section.purchaseLabel()).isEmpty();
        assertThat(section.refusalLine())
                .isEqualTo("Il saldo non basta per prezzo e stipendio delle giornate rimaste");
    }

    @Test
    void aPlayerListedByAClubShowsTheSellerAndForHowManyRounds() {
        Season season = seasonWithRichUser();
        LeagueTeam seller = otherClub(season);
        PlayerId id = seller.playerIds().getFirst();
        listForSale(season, id, seller.name(), SIXTY_PERCENT, THREE_ROUNDS);
        PurchaseQuote quote = desk.quoteOf(season, id);

        TransferSectionView section = presenter.transferOf(season, id);

        assertThat(section.sellerLine()).isEqualTo("Venditore: " + seller.name());
        assertThat(section.listedLine()).isEqualTo("In vendita da 3 giornate");
        assertThat(section.priceLine()).isEqualTo("Prezzo: " + money.formatPlayerAmount(quote.priceThousands()));
    }

    @Test
    void aPlayerListedForOneRoundUsesTheSingularForm() {
        Season season = seasonWithRichUser();
        LeagueTeam seller = otherClub(season);
        PlayerId id = seller.playerIds().getFirst();
        listForSale(season, id, seller.name(), SIXTY_PERCENT, 1);

        TransferSectionView section = presenter.transferOf(season, id);

        assertThat(section.listedLine()).isEqualTo("In vendita da 1 giornata");
    }

    @Test
    void aPlayerNotOnTheMarketHasNoTransferSection() {
        Season season = seasonWithRichUser();
        PlayerId rostered = otherClub(season).playerIds().getFirst();

        TransferSectionView section = presenter.transferOf(season, rostered);

        assertThat(section).isEqualTo(TransferSectionView.none());
    }

    @Test
    void withoutTheEconomyTheMarketPartsAreEmpty() {
        Season season = Season.started(leagueWithUser());
        PlayerId anyPlayer = otherClub(season).playerIds().getFirst();
        PlayerId userPlayer = userTeamOf(season).playerIds().getFirst();

        assertThat(presenter.transferOf(season, anyPlayer)).isEqualTo(TransferSectionView.none());
        assertThat(presenter.saleOf(season, userPlayer)).isEqualTo(SaleSectionView.none());
    }

    @Test
    void afterTheLastRoundNoPurchaseAndNoSaleAreOffered() {
        Season season = seasonWithRichUser();
        LeagueSimulator.standard().simulateSeason(season);
        forceUserBalance(season, RICH_BALANCE);
        FreeAgent agent = season.market().freeAgents().getFirst();
        PlayerId userPlayer = userTeamOf(season).playerIds().getFirst();

        TransferSectionView transfer = presenter.transferOf(season, agent.id());
        SaleSectionView sale = presenter.saleOf(season, userPlayer);

        assertThat(season.isOver()).isTrue();
        assertThat(transfer.purchaseOffered()).isFalse();
        assertThat(transfer.refusalLine()).isEqualTo("Il mercato è chiuso: la stagione è finita");
        assertThat(sale.saleOffered()).isFalse();
        assertThat(sale.refusalLine()).isEqualTo("Il mercato è chiuso: la stagione è finita");
        assertThat(presenter.buy(season, agent.id())).isEqualTo("Il mercato è chiuso: la stagione è finita");
    }

    @Test
    void theSaleOptionsGoFromAHundredToThirtyPercentWithTheirAmounts() {
        Season season = seasonWithRichUser();
        LeagueTeam user = userTeamOf(season);
        int index = indexOfFirst(user, Role.DEFENDER);
        PlayerId id = user.playerIds().get(index);
        Player player = user.squad().players().get(index);

        SaleSectionView sale = presenter.saleOf(season, id);

        assertThat(sale.saleOffered()).isTrue();
        assertThat(sale.options()).extracting(SaleOptionView::percent)
                .containsExactly(100, 90, 80, 70, 60, 50, 40, 30);
        SaleOptionView first = sale.options().getFirst();
        SaleOptionView last = sale.options().getLast();
        assertThat(first.label()).isEqualTo("Al 100%: " + money.formatPlayerAmount(priceRule.priceOf(player, FULL_PERCENT)));
        assertThat(last.label()).isEqualTo("Al 30%: " + money.formatPlayerAmount(priceRule.priceOf(player, LOWEST_PERCENT)));
        assertThat(sale.listed()).isFalse();
        assertThat(sale.refusalLine()).isEmpty();
        assertThat(sale.withdrawLabel()).isEmpty();
    }

    @Test
    void aListedPlayerShowsPricePercentAndRoundsAndOffersTheWithdrawal() {
        Season season = seasonWithRichUser();
        LeagueTeam user = userTeamOf(season);
        int index = indexOfFirst(user, Role.DEFENDER);
        PlayerId id = user.playerIds().get(index);
        Player player = user.squad().players().get(index);
        listForSale(season, id, user.name(), SIXTY_PERCENT, NEW_LISTING);
        String price = money.formatPlayerAmount(priceRule.priceOf(player, SIXTY_PERCENT));

        SaleSectionView sale = presenter.saleOf(season, id);

        assertThat(sale.listed()).isTrue();
        assertThat(sale.saleOffered()).isFalse();
        assertThat(sale.options()).isEmpty();
        assertThat(sale.listedLine()).isEqualTo("In vendita a " + price + " (60%) da 0 giornate");
        assertThat(sale.withdrawLabel()).isEqualTo("Ritira dal mercato");
        listForSale(season, id, user.name(), SIXTY_PERCENT, 1);
        assertThat(presenter.saleOf(season, id).listedLine())
                .isEqualTo("In vendita a " + price + " (60%) da 1 giornata");
    }

    @Test
    void aSaleThatEmptiesADepartmentIsRefusedWithTheDepartmentName() {
        Season season = seasonWithRichUser();
        LeagueTeam user = userTeamOf(season);
        PlayerId goalkeeper = user.playerIds().get(indexOfFirst(user, Role.GOALKEEPER));
        String expected = "Il reparto " + roleWording.describe(Role.GOALKEEPER) + " scenderebbe sotto il suo minimo";

        SaleSectionView sale = presenter.saleOf(season, goalkeeper);
        String response = presenter.list(season, goalkeeper, FULL_PERCENT);

        assertThat(sale.saleOffered()).isFalse();
        assertThat(sale.refusalLine()).isEqualTo(expected);
        assertThat(response).isEqualTo(expected);
    }

    @Test
    void aSaleBelowTheRosterMinimumIsRefusedWithItsOwnText() {
        Season season = seasonWithRichUser();
        shrinkUserRosterTo(season, marketProfile.roster().minimumPlayers());
        LeagueTeam user = userTeamOf(season);
        PlayerId extra = playerWithSurplusOf(season, user);

        SaleSectionView sale = presenter.saleOf(season, extra);

        assertThat(sale.saleOffered()).isFalse();
        assertThat(sale.refusalLine()).isEqualTo("La rosa scenderebbe sotto il minimo di giocatori");
    }

    @Test
    void buyingTakesThePlayerIntoTheRosterAndSaysSo() {
        Season season = seasonWithRichUser();
        FreeAgent agent = season.market().freeAgents().getFirst();
        String userTeam = season.league().userTeamName();

        String response = presenter.buy(season, agent.id());

        assertThat(response).isEqualTo("Giocatore acquistato");
        assertThat(season.league().teamNameOf(agent.id())).contains(userTeam);
    }

    @Test
    void everyPurchaseRefusalHasItsText() {
        Season season = seasonWithRichUser();
        FreeAgent agent = season.market().freeAgents().getFirst();
        PlayerId otherClubPlayer = otherClub(season).playerIds().getFirst();
        LeagueTeam user = userTeamOf(season);
        PlayerId ownListed = user.playerIds().getFirst();
        listForSale(season, ownListed, user.name(), FULL_PERCENT, NEW_LISTING);

        assertThat(presenter.buy(season, otherClubPlayer)).isEqualTo("Il giocatore non è più sul mercato");
        assertThat(presenter.buy(season, ownListed)).isEqualTo("Il giocatore è già della tua squadra");
        forceUserBalance(season, EMPTY_BALANCE);
        assertThat(presenter.buy(season, agent.id()))
                .isEqualTo("Il saldo non basta per prezzo e stipendio delle giornate rimaste");
    }

    @Test
    void aFullRosterRefusesFurtherPurchases() {
        Season season = seasonWithRichUser();
        int room = marketProfile.roster().maximumPlayers() - SquadGenerator.ROSTER_SIZE;
        List<FreeAgent> agents = season.market().freeAgents();

        for (int purchase = 0; purchase < room; purchase++) {
            PlayerId id = agents.get(purchase).id();
            assertThat(presenter.buy(season, id)).as("purchase " + purchase).isEqualTo("Giocatore acquistato");
        }
        PlayerId oneMore = agents.get(room).id();

        assertThat(presenter.buy(season, oneMore)).isEqualTo("La rosa ha già il massimo dei giocatori");
    }

    @Test
    void listingAndWithdrawingHaveTheirTextsAndEffects() {
        Season season = seasonWithRichUser();
        LeagueTeam user = userTeamOf(season);
        PlayerId id = user.playerIds().get(indexOfFirst(user, Role.DEFENDER));

        assertThat(presenter.list(season, id, SIXTY_PERCENT)).isEqualTo("Giocatore messo in vendita");
        assertThat(season.market().listingOf(id)).isPresent();
        assertThat(presenter.list(season, id, SIXTY_PERCENT)).isEqualTo("Il giocatore è già in vendita");
        assertThat(presenter.withdraw(season, id)).isEqualTo("Giocatore ritirato dal mercato");
        assertThat(season.market().listingOf(id)).isEmpty();
        assertThat(presenter.withdraw(season, id)).isEqualTo("Il giocatore non è in vendita");
        assertThat(presenter.list(season, id, OFF_STEP_PERCENT)).isEqualTo("Percentuale non ammessa");
    }

    @Test
    void withoutTheEconomyTheResponsesSayTheAccountsAreNotOpen() {
        Season season = Season.started(leagueWithUser());
        PlayerId anyPlayer = userTeamOf(season).playerIds().getFirst();

        assertThat(presenter.list(season, anyPlayer, FULL_PERCENT))
                .isEqualTo("In questa lega i conti non sono aperti");
        assertThat(presenter.buy(season, anyPlayer)).isEqualTo("In questa lega i conti non sono aperti");
    }

    @Test
    void theSaleMarkIsWrittenOnlyForPlayersListedByTheUser() {
        Season season = seasonWithRichUser();
        LeagueTeam user = userTeamOf(season);
        LeagueTeam seller = otherClub(season);
        PlayerId userListed = user.playerIds().getFirst();
        PlayerId otherListed = seller.playerIds().getFirst();
        PlayerId notListed = user.playerIds().getLast();
        listForSale(season, userListed, user.name(), FULL_PERCENT, NEW_LISTING);
        listForSale(season, otherListed, seller.name(), FULL_PERCENT, NEW_LISTING);

        assertThat(presenter.saleMarkOf(season, userListed)).isEqualTo("V");
        assertThat(presenter.saleMarkOf(season, otherListed)).isEmpty();
        assertThat(presenter.saleMarkOf(season, notListed)).isEmpty();
    }

    private Optional<FreeAgent> freeAgentWhere(Season season, Predicate<PurchaseQuote> condition) {
        return season.market().freeAgents().stream()
                .filter(agent -> condition.test(desk.quoteOf(season, agent.id())))
                .findFirst();
    }

    private Season seasonWithRichUser() {
        Season season = starter.start(leagueWithUser());
        List<FreeAgent> freeAgents = season.market().freeAgents();
        season.recordMarket(TransferMarket.of(freeAgents, List.of(), List.of()));
        forceUserBalance(season, RICH_BALANCE);
        return season;
    }

    private void forceUserBalance(Season season, int balanceThousands) {
        LeagueEconomy economy = season.economy();
        String userTeam = season.league().userTeamName();
        ClubAccount opened = economy.account(userTeam);
        List<FinancialMovement> noMovements = List.of();
        ClubAccount forced = new ClubAccount(opened.size(), balanceThousands, noMovements);
        LeagueEconomy withForcedBalance = economy.withAccount(userTeam, forced);
        season.recordEconomy(withForcedBalance);
    }

    private void listForSale(Season season, PlayerId id, String seller, int percent, int listedRounds) {
        SaleListing listing = new SaleListing(id, seller, percent, listedRounds);
        TransferMarket withoutListing = season.market().withoutListing(id);
        TransferMarket withListing = withoutListing.withListing(listing);
        season.recordMarket(withListing);
    }

    private void shrinkUserRosterTo(Season season, int size) {
        String buyer = otherClub(season).name();
        while (userTeamOf(season).squad().players().size() > size) {
            PlayerId id = playerWithSurplusOf(season, userTeamOf(season));
            listForSale(season, id, season.league().userTeamName(), FULL_PERCENT, NEW_LISTING);
            MarketChange change = executor.execute(season, id, buyer, TransferReason.USER_PURCHASE, false);
            season.recordMarketChange(change);
        }
    }

    private PlayerId playerWithSurplusOf(Season season, LeagueTeam user) {
        Squad squad = user.squad();
        List<Player> players = squad.players();
        for (int index = 0; index < players.size(); index++) {
            if (rosterRule.surplusOverMinimum(squad, players.get(index).role()) > 0) {
                return user.playerIds().get(index);
            }
        }
        throw new IllegalStateException("the user roster has no department above its minimum");
    }

    private int indexOfFirst(LeagueTeam team, Role role) {
        List<Player> players = team.squad().players();
        for (int index = 0; index < players.size(); index++) {
            if (players.get(index).role() == role) {
                return index;
            }
        }
        throw new IllegalStateException("no " + role + " in " + team.name());
    }

    private LeagueTeam userTeamOf(Season season) {
        String userTeam = season.league().userTeamName();
        return season.league().teamNamed(userTeam);
    }

    private LeagueTeam otherClub(Season season) {
        String userTeam = season.league().userTeamName();
        return season.league().groups().getFirst().teams().stream()
                .filter(team -> !team.name().equals(userTeam))
                .findFirst()
                .orElseThrow();
    }

    private TransferExecutor standardExecutor() {
        PreferredTermRule termRule = PreferredTermRule.of(economyProfile.term(), valuer);
        RenewalDemandCalculator demandCalculator = RenewalDemandCalculator.of(economyProfile.demand(), valuer);
        return TransferExecutor.of(economyProfile, termRule, demandCalculator, priceRule);
    }

    private static League leagueWithUser() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 3, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 3, 55, 61);
        DivisionProfile upper = new DivisionProfile("A", 1, List.of(medium, weak), 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, ageProfile);
        League league = LeagueFactory.standard().create(profile, LEAGUE_SEED);
        String firstTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(firstTeam);
    }
}
