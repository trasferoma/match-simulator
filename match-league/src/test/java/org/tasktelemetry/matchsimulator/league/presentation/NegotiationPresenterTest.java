package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.presentation.ContractSeasons.FIRST_PLAYER;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationPhase;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalPrices;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalTalks;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TermPrice;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class NegotiationPresenterTest {

    private static final int SALARY = 420;
    private static final int PREFERRED_YEARS = 2;
    private static final int START_PATIENCE = 3;
    private static final int FULL_GAP = RenewalTalks.FULL_GAP_PERMILLE;
    private static final int HALF_GAP = 500;
    private static final int MINIMUM_OF_TWO_YEARS = 940;
    private static final int MINIMUM_OF_ONE_AND_THREE_YEARS = 950;
    private static final String MISSING_AMOUNT_UNIT = ".*\\d (mila|mln).*";

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final MoneyFormatter money = new MoneyFormatter(messages);
    private final NegotiationPresenter presenter = NegotiationPresenter.standard(messages);

    @Test
    void anOpenTalkShowsTheMoodTheRequestTheThreeTermsAndTheOffers() {
        Season season = seasonWithExpiringFirstPlayer();
        register(season, openTalks(START_PATIENCE, 0, FULL_GAP, PREFERRED_YEARS));

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);

        assertThat(view.moodLine()).isEqualTo("Disponibile a trattare");
        assertThat(view.requestLine()).isEqualTo("Chiede 1,0 mln l'anno");
        assertThat(view.selectedYears()).isEqualTo(PREFERRED_YEARS);
        assertThat(view.offerEnabled()).isTrue();
        assertThat(view.reopenEnabled()).isFalse();
        assertThat(view.reopenLine()).isEmpty();
        assertThat(view.reopenLabel()).isEmpty();
    }

    @Test
    void theMoodIsToldInWordsFromTheRemainingPatience() {
        Season season = seasonWithExpiringFirstPlayer();

        register(season, openTalks(2, 0, FULL_GAP, PREFERRED_YEARS));
        String impatient = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS).moodLine();
        register(season, openTalks(1, 0, FULL_GAP, PREFERRED_YEARS));
        String tired = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS).moodLine();

        assertThat(impatient).isEqualTo("Spazientito");
        assertThat(tired).isEqualTo("Stanco di trattare: la prossima offerta non accolta rompe la trattativa");
    }

    @Test
    void theThreeTermsShowTheirPriceAndTheChosenOneIsSelected() {
        Season season = seasonWithExpiringFirstPlayer();
        register(season, openTalks(START_PATIENCE, 0, FULL_GAP, PREFERRED_YEARS));

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);

        assertThat(view.termOptions()).containsExactly(
                new TermOptionView(1, "1 anno: 1,1 mln", false),
                new TermOptionView(2, "2 anni: 1,0 mln", true),
                new TermOptionView(3, "3 anni: 1,1 mln", false));
    }

    @Test
    void theChosenTermChangesTheRequestAndTheSelectionButNotTheState() {
        Season season = seasonWithExpiringFirstPlayer();
        RenewalTalks talks = openTalks(START_PATIENCE, 0, FULL_GAP, PREFERRED_YEARS);
        register(season, talks);

        NegotiationView threeYears = presenter.viewOf(season, FIRST_PLAYER, 3);
        NegotiationView oneYear = presenter.viewOf(season, FIRST_PLAYER, 1);

        assertThat(threeYears.selectedYears()).isEqualTo(3);
        assertThat(threeYears.requestLine()).isEqualTo("Chiede 1,1 mln l'anno");
        assertThat(threeYears.termOptions()).extracting(TermOptionView::selected)
                .containsExactly(false, false, true);
        assertThat(oneYear.selectedYears()).isEqualTo(1);
        assertThat(oneYear.termOptions()).extracting(TermOptionView::selected)
                .containsExactly(true, false, false);
        assertThat(registeredTalks(season)).isEqualTo(talks);
    }

    @Test
    void aChosenTermOutsideOneToThreeFallsBackToTheLastTermOfTheTalks() {
        Season season = seasonWithExpiringFirstPlayer();
        register(season, openTalks(START_PATIENCE, 0, FULL_GAP, 3));

        int fromZero = presenter.viewOf(season, FIRST_PLAYER, 0).selectedYears();
        int fromFour = presenter.viewOf(season, FIRST_PLAYER, 4).selectedYears();
        int fromNegative = presenter.viewOf(season, FIRST_PLAYER, -1).selectedYears();

        assertThat(fromZero).isEqualTo(3);
        assertThat(fromFour).isEqualTo(3);
        assertThat(fromNegative).isEqualTo(3);
    }

    @Test
    void theTalksOfAPlayerWithoutOffersAreProspectiveAndNothingIsRegistered() {
        Season season = seasonWithExpiringFirstPlayer();

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, 0);

        assertThat(view.offerEnabled()).isTrue();
        assertThat(view.moodLine()).isEqualTo("Disponibile a trattare");
        assertThat(view.requestLine()).startsWith("Chiede ");
        assertThat(view.termOptions()).hasSize(3);
        assertThat(view.termOptions()).filteredOn(TermOptionView::selected).hasSize(1);
        assertThat(view.offerOptions()).isNotEmpty();
        assertThat(season.negotiations().isEmpty()).isTrue();
    }

    @Test
    void theOffersAreTheProfileStepsOfTheCurrentRequestWithTheirAmountsAlreadyComputed() {
        Season season = seasonWithExpiringFirstPlayer();
        register(season, openTalks(START_PATIENCE, 0, FULL_GAP, PREFERRED_YEARS));

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);

        assertThat(view.offerOptions()).containsExactly(
                new OfferOptionView("Accetta: 1,0 mln", 1008),
                new OfferOptionView("Offri 958 mila (95%)", 958),
                new OfferOptionView("Offri 907 mila (90%)", 907),
                new OfferOptionView("Offri 806 mila (80%)", 806),
                new OfferOptionView("Offri 706 mila (70%)", 706));
    }

    @Test
    void theOffersFollowTheRequestAfterADescentAndTheChosenTerm() {
        Season season = seasonWithExpiringFirstPlayer();
        register(season, openTalks(START_PATIENCE, 0, HALF_GAP, PREFERRED_YEARS));

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);

        assertThat(view.requestLine()).isEqualTo("Chiede 974 mila l'anno");
        assertThat(view.offerOptions()).extracting(OfferOptionView::amountThousands)
                .containsExactly(974, 925, 877, 779, 682);
        assertThat(view.offerOptions().get(0).label()).isEqualTo("Accetta: 974 mila");
        assertThat(view.offerOptions().get(1).label()).isEqualTo("Offri 925 mila (95%)");
    }

    @Test
    void offersThatRoundToTheSameAmountAreShownOnce() {
        Season season = seasonWithExpiringFirstPlayer();
        register(season, openTalks(START_PATIENCE, 0, FULL_GAP, PREFERRED_YEARS, pricesOfTenThousandEverywhere()));

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);

        assertThat(view.offerOptions()).containsExactly(
                new OfferOptionView("Accetta: 10 mila", 10),
                new OfferOptionView("Offri 9 mila (90%)", 9),
                new OfferOptionView("Offri 8 mila (80%)", 8),
                new OfferOptionView("Offri 7 mila (70%)", 7));
    }

    @Test
    void theMotivesOfThePriceListAndOfTheChosenTermHaveTheirOwnWords() {
        Season season = seasonWithExpiringFirstPlayer();
        register(season, openTalks(START_PATIENCE, 0, FULL_GAP, PREFERRED_YEARS));

        NegotiationView preferred = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);
        NegotiationView distant = presenter.viewOf(season, FIRST_PLAYER, 3);

        List<String> listMotives = List.of(
                "Ha giocato quasi sempre -5%",
                "Ha giocato poco: vuole di più +4%",
                "Si trova bene in squadra -3%",
                "Si sente più forte della squadra +6%");
        assertThat(preferred.motiveLines()).containsExactlyElementsOf(listMotives);
        assertThat(distant.motiveLines()).containsExactlyElementsOf(Stream.concat(listMotives.stream(),
                Stream.of("Durata lontana da quella che preferisce +8%")).toList());
    }

    @Test
    void everyBreakAddsItsLine() {
        Season season = seasonWithExpiringFirstPlayer();
        register(season, openTalks(START_PATIENCE, 2, FULL_GAP, PREFERRED_YEARS));

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);

        assertThat(view.motiveLines()).filteredOn("Trattativa rotta +10%"::equals).hasSize(2);
        assertThat(view.offerEnabled()).isTrue();
    }

    @Test
    void theMinimumOfThePriceListIsNotInAnyTextNorAmountOfAnOpenTalk() {
        Season season = seasonWithExpiringFirstPlayer();
        register(season, openTalks(START_PATIENCE, 0, FULL_GAP, PREFERRED_YEARS));
        List<String> minimumTexts = List.of(money.format(MINIMUM_OF_TWO_YEARS),
                money.format(MINIMUM_OF_ONE_AND_THREE_YEARS));

        List<NegotiationView> views = List.of(
                presenter.viewOf(season, FIRST_PLAYER, 1),
                presenter.viewOf(season, FIRST_PLAYER, 2),
                presenter.viewOf(season, FIRST_PLAYER, 3));

        for (NegotiationView view : views) {
            assertThat(textsOf(view)).noneMatch(text -> minimumTexts.stream().anyMatch(text::contains));
            assertThat(view.offerOptions()).extracting(OfferOptionView::amountThousands)
                    .doesNotContain(MINIMUM_OF_TWO_YEARS, MINIMUM_OF_ONE_AND_THREE_YEARS);
        }
    }

    @Test
    void theMinimumRaisedByTheBreaksIsNotShownEither() {
        Season season = seasonWithExpiringFirstPlayer();
        register(season, openTalks(START_PATIENCE, 2, FULL_GAP, PREFERRED_YEARS));

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);

        assertThat(view.requestLine()).isEqualTo("Chiede 1,2 mln l'anno");
        assertThat(view.offerOptions().get(0).amountThousands()).isEqualTo(1210);
        assertThat(view.offerOptions()).extracting(OfferOptionView::amountThousands)
                .doesNotContain(1128, 1140);
    }

    @Test
    void aBrokenTalkReopenableNowShowsTheLineAndTheButtonAndNoRequest() {
        Season season = seasonWithExpiringFirstPlayer();
        closeRounds(season, 2);
        register(season, brokenTalks(2));

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);

        assertThat(view.reopenLine()).isEqualTo("Trattativa rotta: riapribile dopo la giornata 2");
        assertThat(view.reopenEnabled()).isTrue();
        assertThat(view.reopenLabel()).isEqualTo("Riapri la trattativa");
        assertNoRequestNorOffer(view);
    }

    @Test
    void aBrokenTalkNotYetReopenableShowsTheLineWithoutTheButton() {
        Season season = seasonWithExpiringFirstPlayer();
        closeRounds(season, 2);
        register(season, brokenTalks(4));

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);

        assertThat(view.reopenLine()).isEqualTo("Trattativa rotta: riapribile dopo la giornata 4");
        assertThat(view.reopenEnabled()).isFalse();
        assertThat(view.reopenLabel()).isEmpty();
        assertNoRequestNorOffer(view);
    }

    @Test
    void aBrokenTalkThatCannotBeReopenedAnymoreSaysSo() {
        Season season = seasonWithExpiringFirstPlayer();
        closeRounds(season, 2);
        register(season, brokenTalks(ContractSeasons.ROUNDS_OF_A_GROUP_OF_FOUR));

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);

        assertThat(view.reopenLine()).isEqualTo("Trattativa rotta: non più riapribile in questa stagione");
        assertThat(view.reopenEnabled()).isFalse();
        assertThat(view.reopenLabel()).isEmpty();
        assertNoRequestNorOffer(view);
    }

    @Test
    void aClosedTalkTellsThePlayerWillLeaveAndOffersNothing() {
        Season season = seasonWithExpiringFirstPlayer();
        register(season, closedTalks());

        NegotiationView view = presenter.viewOf(season, FIRST_PLAYER, PREFERRED_YEARS);

        assertThat(view.reopenLine())
                .isEqualTo("Trattativa chiusa: il giocatore non rinnoverà e lascerà la squadra a fine stagione");
        assertThat(view.offerEnabled()).isFalse();
        assertThat(view.reopenEnabled()).isFalse();
        assertNoRequestNorOffer(view);
        assertThat(view.motiveLines()).isEmpty();
    }

    @Test
    void thereIsNoSectionForAContractNotExpiringAlreadyRenewedWithoutEconomyOrAtTheEndOfTheSeason() {
        Season lasting = seasonWithFirstPlayerContract(new PlayerContract(SALARY, 2));
        Season renewed = seasonWithFirstPlayerContract(new PlayerContract(SALARY, 1, new AgreedRenewal(500, 3)));
        Season withoutEconomy = ContractSeasons.startedWithoutEconomy();
        Season over = ContractSeasons.finishedWithEconomy();
        ContractSeasons.giveUserPlayerAContract(over, FIRST_PLAYER, new PlayerContract(SALARY, 1));

        assertThat(presenter.viewOf(lasting, FIRST_PLAYER, 0)).isEqualTo(NegotiationView.none());
        assertThat(presenter.viewOf(renewed, FIRST_PLAYER, 0)).isEqualTo(NegotiationView.none());
        assertThat(presenter.viewOf(withoutEconomy, FIRST_PLAYER, 0)).isEqualTo(NegotiationView.none());
        assertThat(presenter.viewOf(over, FIRST_PLAYER, 0)).isEqualTo(NegotiationView.none());
    }

    @Test
    void anOfferAtTheEndOfTheSeasonIsAnsweredThatTheContractsAreClosed() {
        Season over = ContractSeasons.finishedWithEconomy();
        ContractSeasons.giveUserPlayerAContract(over, FIRST_PLAYER,
                new PlayerContract(SALARY, PlayerContract.EXPIRING_YEARS));

        String answer = presenter.offer(over, FIRST_PLAYER, PREFERRED_YEARS, 900);

        assertThat(answer).isEqualTo("La stagione è finita: i contratti si sono chiusi");
    }

    @Test
    void anIndexOutsideTheRosterAndAMissingSeasonAreRefused() {
        Season season = seasonWithExpiringFirstPlayer();

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.viewOf(season, 99, 0));
        assertThatNullPointerException().isThrownBy(() -> presenter.viewOf(null, FIRST_PLAYER, 0));
        assertThatNullPointerException().isThrownBy(() -> presenter.offer(null, FIRST_PLAYER, 2, 900));
        assertThatNullPointerException().isThrownBy(() -> presenter.reopen(null, FIRST_PLAYER));
        assertThatNullPointerException().isThrownBy(() -> NegotiationPresenter.standard(null));
    }

    private void assertNoRequestNorOffer(NegotiationView view) {
        assertThat(view.moodLine()).isEmpty();
        assertThat(view.requestLine()).isEmpty();
        assertThat(view.termOptions()).isEmpty();
        assertThat(view.offerOptions()).isEmpty();
        assertThat(view.offerEnabled()).isFalse();
        assertThat(textsOf(view)).noneMatch(text -> text.matches(MISSING_AMOUNT_UNIT));
    }

    private List<String> textsOf(NegotiationView view) {
        Stream<String> lines = Stream.of(view.moodLine(), view.requestLine(), view.reopenLine(),
                view.reopenLabel());
        Stream<String> termLabels = view.termOptions().stream().map(TermOptionView::label);
        Stream<String> offerLabels = view.offerOptions().stream().map(OfferOptionView::label);
        return Stream.of(lines, termLabels, offerLabels, view.motiveLines().stream())
                .flatMap(stream -> stream)
                .toList();
    }

    private Season seasonWithExpiringFirstPlayer() {
        return seasonWithFirstPlayerContract(new PlayerContract(SALARY, PlayerContract.EXPIRING_YEARS));
    }

    private Season seasonWithFirstPlayerContract(PlayerContract contract) {
        Season season = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveUserPlayerAContract(season, FIRST_PLAYER, contract);
        return season;
    }

    private void register(Season season, RenewalTalks talks) {
        PlayerKey key = ContractSeasons.userKey(season, FIRST_PLAYER);
        SeasonNegotiations negotiations = season.negotiations();
        TalksBook book = negotiations.talks().with(key, talks);
        season.recordNegotiations(negotiations.withTalks(book));
    }

    private RenewalTalks registeredTalks(Season season) {
        PlayerKey key = ContractSeasons.userKey(season, FIRST_PLAYER);
        return season.negotiations().talks().talksOf(key).orElseThrow();
    }

    private RenewalTalks openTalks(int patience, int breaks, int remainingGap, int lastYears) {
        return openTalks(patience, breaks, remainingGap, lastYears, prices());
    }

    private RenewalTalks openTalks(int patience, int breaks, int remainingGap, int lastYears, RenewalPrices prices) {
        return new RenewalTalks(NegotiationPhase.OPEN, prices, remainingGap, patience, START_PATIENCE, breaks, 0,
                lastYears);
    }

    private RenewalTalks brokenTalks(int reopenAfterRounds) {
        return new RenewalTalks(NegotiationPhase.BROKEN, prices(), FULL_GAP, 0, START_PATIENCE, 1,
                reopenAfterRounds, PREFERRED_YEARS);
    }

    private RenewalTalks closedTalks() {
        return new RenewalTalks(NegotiationPhase.CLOSED, prices(), FULL_GAP, 0, START_PATIENCE, 2, 0,
                PREFERRED_YEARS);
    }

    private RenewalPrices prices() {
        List<DemandMotive> motives = List.of(
                new DemandMotive(DemandReason.REGULAR_STARTER, -5),
                new DemandMotive(DemandReason.LITTLE_PLAYING_TIME, 4),
                new DemandMotive(DemandReason.COMFORTABLE_IN_TEAM, -3),
                new DemandMotive(DemandReason.OUTGROWN_TEAM, 6));
        List<TermPrice> terms = List.of(
                new TermPrice(1, MINIMUM_OF_ONE_AND_THREE_YEARS, 1104),
                new TermPrice(2, MINIMUM_OF_TWO_YEARS, 1008),
                new TermPrice(3, MINIMUM_OF_ONE_AND_THREE_YEARS, 1104));
        return new RenewalPrices(PREFERRED_YEARS, motives, terms);
    }

    private RenewalPrices pricesOfTenThousandEverywhere() {
        List<DemandMotive> noMotives = List.of();
        List<TermPrice> terms = List.of(new TermPrice(1, 10, 10), new TermPrice(2, 10, 10),
                new TermPrice(3, 10, 10));
        return new RenewalPrices(PREFERRED_YEARS, noMotives, terms);
    }

    private void closeRounds(Season season, int count) {
        for (int closed = 0; closed < count; closed++) {
            int round = season.nextRound();
            List<MatchResult> results = goallessResultsOf(season.league(), round);
            season.closeRound(results);
        }
    }

    private List<MatchResult> goallessResultsOf(League league, int round) {
        List<Fixture> fixtures = league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .toList();
        return fixtures.stream()
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
    }
}
