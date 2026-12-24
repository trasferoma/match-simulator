package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor.PurchaseTerms;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferPriceRule;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class MarketPresenterTest {

    private static final long LEAGUE_SEED = 77L;
    private static final int BANDS = 4;
    private static final int[] BAND_LOWER_BOUNDS = {0, 600, 1600, 3200};
    private static final int[] BAND_UPPER_BOUNDS = {600, 1600, 3200, Integer.MAX_VALUE};
    private static final int FULL_PERCENT = 100;
    private static final int NEW_LISTING = 0;

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final RoleWording roleWording = new RoleWording(UserMessages.italian());
    private final StarScale scale = StarScaleDeriver.standard().derive(LeagueProfile.defaults());
    private final StarRater starRater = new StarRater(scale);
    private final MarketPresenter presenter = MarketPresenter.standard(messages, roleWording, starRater);
    private final PlayerValuer valuer = PlayerValuer.of(EconomyProfile.defaults().value(), scale);
    private final TransferPriceRule priceRule = TransferPriceRule.of(MarketProfile.defaults().price(), valuer);
    private final TransferExecutor executor = TransferExecutor.of(EconomyProfile.defaults(),
            RenewalDemandCalculator.of(EconomyProfile.defaults().demand(), valuer), priceRule);
    private final MoneyFormatter moneyFormatter = new MoneyFormatter(messages);
    private final FirstSeasonStarter starter = FirstSeasonStarter.standard();

    @Test
    void theScreenHasTheTitleTheBandsAndTheDepartments() {
        Season season = seasonWithFreeAgentsOnly();

        MarketView view = presenter.viewOf(season, MarketFilterView.all());

        assertThat(view.title()).isEqualTo("Mercato");
        assertThat(view.bandLabels()).containsExactly("Tutte le fasce", "Fino a 600K", "Da 600K a 1.600K",
                "Da 1.600K a 3.200K", "Oltre 3.200K");
        assertThat(view.roleLabels()).containsExactly("Tutti i reparti", roleWording.describe(Role.GOALKEEPER),
                roleWording.describe(Role.DEFENDER), roleWording.describe(Role.MIDFIELDER),
                roleWording.describe(Role.FORWARD));
        assertThat(view.filter()).isEqualTo(MarketFilterView.all());
    }

    @Test
    void withoutFilterEveryPlayerOnTheMarketIsListed() {
        Season season = seasonWithFreeAgentsOnly();
        List<FreeAgent> freeAgents = season.market().freeAgents();

        MarketView view = presenter.viewOf(season, MarketFilterView.all());

        List<Integer> expected = freeAgents.stream()
                .map(agent -> agent.id().value())
                .toList();
        assertThat(expected).isNotEmpty();
        assertThat(view.lines()).extracting(MarketLineView::playerId).containsExactlyInAnyOrderElementsOf(expected);
        assertThat(view.emptyLine()).isEmpty();
        assertThat(view.closedLine()).isEmpty();
    }

    @Test
    void linesAreSortedByDecreasingKeySkillRatingThenByIdentifier() {
        Season season = seasonWithFreeAgentsOnly();
        Comparator<FreeAgent> byDecreasingRating = Comparator
                .comparingDouble((FreeAgent agent) -> starRater.ratingOf(agent.player()))
                .reversed();
        Comparator<FreeAgent> byRatingThenId = byDecreasingRating.thenComparing(FreeAgent::id);
        List<Integer> expected = season.market().freeAgents().stream()
                .sorted(byRatingThenId)
                .map(agent -> agent.id().value())
                .toList();

        MarketView view = presenter.viewOf(season, MarketFilterView.all());

        assertThat(view.lines()).extracting(MarketLineView::playerId).containsExactlyElementsOf(expected);
    }

    @Test
    void aDepartmentFilterKeepsOnlyThatDepartment() {
        Season season = seasonWithFreeAgentsOnly();
        long goalkeepers = season.market().freeAgents().stream()
                .filter(agent -> agent.player().role() == Role.GOALKEEPER)
                .count();
        MarketFilterView onlyGoalkeepers = new MarketFilterView(MarketFilterView.ALL_BANDS,
                Optional.of(Role.GOALKEEPER));

        MarketView view = presenter.viewOf(season, onlyGoalkeepers);

        assertThat(goalkeepers).isPositive();
        assertThat(view.lines()).hasSize((int) goalkeepers);
        assertThat(view.lines()).extracting(MarketLineView::roleLabel)
                .containsOnly(roleWording.describe(Role.GOALKEEPER));
        assertThat(view.filter()).isEqualTo(onlyGoalkeepers);
    }

    @Test
    void thePriceBandsSplitTheMarketWithoutOverlaps() {
        Season season = seasonWithFreeAgentsOnly();
        int total = season.market().freeAgents().size();
        int listedInTheBands = 0;

        for (int band = 0; band < BANDS; band++) {
            MarketFilterView inTheBand = new MarketFilterView(band, Optional.empty());
            MarketView view = presenter.viewOf(season, inTheBand);
            listedInTheBands += view.lines().size();
            for (MarketLineView line : view.lines()) {
                int price = priceOfFreeAgent(season, line.playerId());
                assertThat(price).as("band " + band + " " + line.name())
                        .isGreaterThan(BAND_LOWER_BOUNDS[band])
                        .isLessThanOrEqualTo(BAND_UPPER_BOUNDS[band]);
            }
        }

        assertThat(listedInTheBands).isEqualTo(total);
    }

    @Test
    void aLineShowsTheTotalCostWhileTheBandFiltersOnThePrice() {
        Season season = seasonWithFreeAgentsOnly();
        MarketLineView line = presenter.viewOf(season, MarketFilterView.all()).lines().getFirst();
        PurchaseTerms terms = executor.termsOf(season, new PlayerId(line.playerId()));
        int price = terms.priceThousands();
        int band = bandOfPrice(price);
        MarketFilterView inItsBand = new MarketFilterView(band, Optional.empty());

        MarketView view = presenter.viewOf(season, inItsBand);

        assertThat(terms.remainingSalaryThousands()).isPositive();
        assertThat(line.priceLabel()).isEqualTo(moneyFormatter.formatPlayerAmount(terms.totalThousands()));
        assertThat(line.priceLabel()).isNotEqualTo(moneyFormatter.formatPlayerAmount(price));
        assertThat(view.lines()).extracting(MarketLineView::playerId).contains(line.playerId());
    }

    @Test
    void aLineCarriesNameDepartmentAgeAndStarsOfThePlayer() {
        Season season = seasonWithFreeAgentsOnly();

        MarketView view = presenter.viewOf(season, MarketFilterView.all());

        MarketLineView line = view.lines().getFirst();
        Player player = freeAgentOf(season, line.playerId()).player();
        assertThat(line.name()).isEqualTo(player.name());
        assertThat(line.roleLabel()).isEqualTo(roleWording.describe(player.role()));
        assertThat(line.detailLine()).isEqualTo("Età: " + player.age() + " anni · Svincolato");
        assertThat(line.stars()).isEqualTo(starRater.starsOf(player));
        assertThat(line.maxStars()).isEqualTo(StarRater.MAX_STARS);
        assertThat(line.saleMark()).isEmpty();
        assertThat(line.priceLabel()).isNotBlank();
        assertThat(line.roleSymbol()).isEqualTo(roleWording.symbolOf(player.role())).hasSize(1);
    }

    @Test
    void anEmptyMarketShowsTheEmptyLine() {
        Season season = starter.start(leagueWithUser());
        season.recordMarket(TransferMarket.of(List.of(), List.of(), List.of()));

        MarketView view = presenter.viewOf(season, MarketFilterView.all());

        assertThat(view.lines()).isEmpty();
        assertThat(view.emptyLine()).isEqualTo("Nessun giocatore con questi filtri");
        assertThat(view.closedLine()).isEmpty();
    }

    @Test
    void onlyThePlayersListedByTheUserCarryTheSaleMark() {
        Season season = seasonWithFreeAgentsOnly();
        League league = season.league();
        LeagueTeam userTeam = league.teamNamed(league.userTeamName());
        LeagueTeam otherTeam = league.groups().getFirst().teams().get(1);
        PlayerId userListed = userTeam.playerIds().getFirst();
        PlayerId otherListed = otherTeam.playerIds().getFirst();
        listForSale(season, userListed, userTeam.name());
        listForSale(season, otherListed, otherTeam.name());

        MarketView view = presenter.viewOf(season, MarketFilterView.all());

        List<MarketLineView> marked = view.lines().stream()
                .filter(line -> !line.saleMark().isEmpty())
                .toList();
        assertThat(marked).extracting(MarketLineView::playerId).containsExactly(userListed.value());
        assertThat(marked.getFirst().saleMark()).isEqualTo("V");
        assertThat(view.lines()).extracting(MarketLineView::playerId).contains(otherListed.value());
    }

    @Test
    void aListedPlayerShowsTheSeriesOfTheSellingClub() {
        Season season = seasonWithFreeAgentsOnly();
        League league = season.league();
        LeagueTeam upperTeam = league.groups().getFirst().teams().get(1);
        LeagueTeam lowerTeam = league.groups().getLast().teams().getFirst();
        PlayerId upperListed = upperTeam.playerIds().getFirst();
        PlayerId lowerListed = lowerTeam.playerIds().getFirst();
        listForSale(season, upperListed, upperTeam.name());
        listForSale(season, lowerListed, lowerTeam.name());

        MarketView view = presenter.viewOf(season, MarketFilterView.all());

        assertThat(detailLineOf(view, upperListed)).endsWith(" · Serie A");
        assertThat(detailLineOf(view, lowerListed)).endsWith(" · Serie B");
    }

    @Test
    void theScreenShowsTheCashOfTheUserClub() {
        Season season = seasonWithFreeAgentsOnly();
        forceUserBalance(season, 1500);

        MarketView view = presenter.viewOf(season, MarketFilterView.all());

        assertThat(view.balanceLine()).isEqualTo("Cassa: 1.500K");
    }

    @Test
    void aBandBeyondTheLastIsRefused() {
        Season season = seasonWithFreeAgentsOnly();
        MarketFilterView beyond = new MarketFilterView(BANDS, Optional.empty());

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.viewOf(season, beyond))
                .withMessageContaining("below 4");
    }

    @Test
    void aSeasonWithoutTheEconomyHasNoMarketScreen() {
        Season season = Season.started(leagueWithUser());

        assertThatIllegalStateException()
                .isThrownBy(() -> presenter.viewOf(season, MarketFilterView.all()));
    }

    @Test
    void afterTheLastRoundTheScreenSaysTheMarketIsClosed() {
        Season season = starter.start(leagueWithUser());
        LeagueSimulator.standard().simulateSeason(season);

        MarketView view = presenter.viewOf(season, MarketFilterView.all());

        assertThat(season.isOver()).isTrue();
        assertThat(view.closedLine()).isEqualTo("Mercato chiuso: la stagione è finita");
    }

    private Season seasonWithFreeAgentsOnly() {
        Season season = starter.start(leagueWithUser());
        List<FreeAgent> freeAgents = season.market().freeAgents();
        season.recordMarket(TransferMarket.of(freeAgents, List.of(), List.of()));
        return season;
    }

    private void listForSale(Season season, PlayerId id, String seller) {
        SaleListing listing = new SaleListing(id, seller, FULL_PERCENT, NEW_LISTING);
        TransferMarket withListing = season.market().withListing(listing);
        season.recordMarket(withListing);
    }

    private String detailLineOf(MarketView view, PlayerId id) {
        return view.lines().stream()
                .filter(line -> line.playerId() == id.value())
                .findFirst()
                .orElseThrow()
                .detailLine();
    }

    private void forceUserBalance(Season season, int balanceThousands) {
        LeagueEconomy economy = season.economy();
        String userTeam = season.league().userTeamName();
        ClubAccount opened = economy.account(userTeam);
        List<FinancialMovement> noMovements = List.of();
        ClubAccount forced = new ClubAccount(opened.size(), balanceThousands, noMovements);
        season.recordEconomy(economy.withAccount(userTeam, forced));
    }

    private FreeAgent freeAgentOf(Season season, int playerId) {
        return season.market().freeAgents().stream()
                .filter(agent -> agent.id().value() == playerId)
                .findFirst()
                .orElseThrow();
    }

    private int priceOfFreeAgent(Season season, int playerId) {
        FreeAgent freeAgent = freeAgentOf(season, playerId);
        return priceRule.freeAgentPriceOf(freeAgent.player());
    }

    private int bandOfPrice(int price) {
        int band = 0;
        while (price > BAND_UPPER_BOUNDS[band]) {
            band++;
        }
        return band;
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
