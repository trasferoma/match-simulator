package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.ContractDesk;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FirstSeasonEconomyBuilder;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.economy.ValueProfile;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;

class RenewalTalksDeskTest {

    private static final String ALPHA = "Alpha";
    private static final String BRAVO = "Bravo";
    private static final long SEED = 21L;
    private static final int FIRST_SEASON = 1;
    private static final int FIRST_PLAYER = 0;
    private static final int SEASON_ROUNDS = 6;
    private static final int SALARY = 600;
    private static final int TWO_YEARS = 2;
    private static final int OFFENSIVE_PERCENT = 50;
    private static final int NEAR_PERCENT = 80;
    private static final StarScale SCALE = new StarScale(60, 90);

    private final PlayerId firstPlayerId = leagueOf(ALPHA).idOf(ALPHA, ALPHA + " goalkeeper");
    private final EconomyProfile economy = EconomyProfile.defaults();
    private final NegotiationProfile negotiation = NegotiationProfile.defaults();
    private final PlayerValuer valuer = PlayerValuer.of(thousandValue(), SCALE);
    private final PreferredTermRule termRule = PreferredTermRule.of(economy.term(), valuer);
    private final RenewalDemandCalculator calculator = RenewalDemandCalculator.of(economy.demand(), valuer);
    private final ContractDesk contractDesk = ContractDesk.of(calculator, termRule, PodiumSelector.standard());
    private final AskingPriceRule askingPrice = AskingPriceRule.of(negotiation.reopening());
    private final PatienceRule patienceRule = PatienceRule.of(negotiation.patience());
    private final ReopeningRule reopeningRule = ReopeningRule.of(negotiation.reopening());
    private final RenewalPricesBuilder pricesBuilder = pricesBuilder();
    private final OfferResponseRule responseRule = OfferResponseRule.of(negotiation.offers(),
            negotiation.reopening(), askingPrice);
    private final RenewalTalksDesk desk = RenewalTalksDesk.of(contractDesk, pricesBuilder, responseRule,
            askingPrice, patienceRule, reopeningRule);

    @Test
    void theTalksBeforeAnyOfferAreProspectiveAndNothingIsRegistered() {
        Season season = seasonAtRound(0);

        RenewalTalks talks = desk.talksOf(season, FIRST_PLAYER);

        assertThat(talks.phase()).isEqualTo(NegotiationPhase.OPEN);
        assertThat(talks.prices().priceFor(TWO_YEARS)).isEqualTo(new TermPrice(2, 940, 1008));
        assertThat(talks.remainingGapPermille()).isEqualTo(RenewalTalks.FULL_GAP_PERMILLE);
        assertThat(talks.patience()).isEqualTo(3);
        assertThat(talks.startPatience()).isEqualTo(3);
        assertThat(talks.breaks()).isZero();
        assertThat(talks.lastYears()).isEqualTo(TWO_YEARS);
        assertThat(season.negotiations().isEmpty()).isTrue();
    }

    @Test
    void theProspectiveTalksFollowTheSpecificationExample() {
        Season season = seasonAtRound(0);

        RenewalTalks talks = desk.talksOf(season, FIRST_PLAYER);

        assertThat(askingPrice.requestFor(talks, 2)).isEqualTo(1008);
        assertThat(askingPrice.requestFor(talks, 1)).isEqualTo(1104);
        assertThat(askingPrice.requestFor(talks, 3)).isEqualTo(1104);
        assertThat(askingPrice.minimumFor(talks, 2)).isEqualTo(940);
    }

    @Test
    void afterAnOfferTheTalksOfThePlayerAreTheRegisteredOnes() {
        Season season = seasonAtRound(0);
        offer(season, 2, 910);

        RenewalTalks talks = desk.talksOf(season, FIRST_PLAYER);

        assertThat(talks).isEqualTo(registeredTalks(season));
        assertThat(talks.remainingGapPermille()).isEqualTo(500);
    }

    @Test
    void theSpecificationExampleLowersTheRequestToEachOffer() {
        Season season = seasonAtRound(0);

        TalksReply first = offer(season, 2, 910);
        RenewalTalks afterFirst = registeredTalks(season);
        TalksReply second = offer(season, 2, 880);
        RenewalTalks afterSecond = registeredTalks(season);

        assertThat(first).isEqualTo(new TalksReply(TalksOutcome.REQUEST_LOWERED, 2, 974));
        assertThat(afterFirst.patience()).isEqualTo(2);
        assertThat(patienceRule.moodOf(afterFirst.patience())).isEqualTo(TalksMood.IMPATIENT);
        assertThat(second).isEqualTo(new TalksReply(TalksOutcome.REQUEST_LOWERED, 2, 957));
        assertThat(afterSecond.patience()).isEqualTo(1);
        assertThat(patienceRule.moodOf(afterSecond.patience())).isEqualTo(TalksMood.TIRED);
    }

    @Test
    void theSpecificationExampleSignsAtTheLoweredRequestBelowTheOffer() {
        Season season = seasonAtRound(0);
        offer(season, 2, 910);
        offer(season, 2, 880);

        TalksReply signed = offer(season, 2, 960);

        assertThat(signed).isEqualTo(new TalksReply(TalksOutcome.SIGNED, 2, 957));
    }

    @Test
    void aSignatureRecordsTheAgreedRenewalAndLeavesSalaryYearsAndBalanceAndForgetsTheTalks() {
        Season season = seasonAtRound(0);
        int balanceBefore = season.economy().account(ALPHA).balanceThousands();
        offer(season, 2, 910);
        offer(season, 2, 880);

        offer(season, 2, 960);

        PlayerContract contract = contractOfFirstPlayer(season);
        assertThat(contract.renewal()).contains(new AgreedRenewal(957, 2));
        assertThat(contract.salaryThousands()).isEqualTo(SALARY);
        assertThat(contract.yearsLeft()).isEqualTo(1);
        assertThat(season.economy().account(ALPHA).balanceThousands()).isEqualTo(balanceBefore);
        assertThat(season.negotiations().talks().talksOf(firstPlayerId)).isEmpty();
    }

    @Test
    void anOfferThatReachesTheFirstRequestSignsRightAwayWithoutRegisteringTheTalks() {
        Season season = seasonAtRound(0);

        TalksReply reply = offer(season, 2, 1008);

        assertThat(reply).isEqualTo(new TalksReply(TalksOutcome.SIGNED, 2, 1008));
        assertThat(contractOfFirstPlayer(season).renewal()).contains(new AgreedRenewal(1008, 2));
        assertThat(season.negotiations().isEmpty()).isTrue();
    }

    @Test
    void anOfferBetweenTheLoweredRequestAndTheRequestSignsAtTheLoweredOne() {
        Season season = seasonAtRound(0);

        TalksReply reply = offer(season, 2, 1000);

        assertThat(reply).isEqualTo(new TalksReply(TalksOutcome.SIGNED, 2, 974));
        assertThat(contractOfFirstPlayer(season).renewal()).contains(new AgreedRenewal(974, 2));
    }

    @Test
    void aTiredPlayerSignsAtTheLoweredRequestWhenTheOfferReachesItAndDoesNotBreak() {
        Season season = seasonAtRound(0);
        RenewalTalks tired = openTalksOf(season, 1, 0);
        registerTalks(season, tired);

        TalksReply reply = offer(season, 2, 1000);

        assertThat(reply).isEqualTo(new TalksReply(TalksOutcome.SIGNED, 2, 974));
        assertThat(contractOfFirstPlayer(season).renewal()).contains(new AgreedRenewal(974, 2));
        assertThat(season.negotiations().talks().talksOf(firstPlayerId)).isEmpty();
    }

    @Test
    void theFirstOfferFreezesThePricesWhileThePodiumChanges() {
        Season season = seasonAtRound(0);
        offer(season, 2, 910);
        RenewalTalks frozen = registeredTalks(season);
        SeasonPodiums podiumsBefore = contractDesk.podiumsOf(season);
        recordTheFirstPlayerAsTopScorer(season);
        SeasonPodiums podiumsAfter = contractDesk.podiumsOf(season);
        RenewalPrices repriced = repricedWith(season, podiumsAfter);

        TalksReply second = offer(season, 2, 880);

        assertThat(podiumsAfter).isNotEqualTo(podiumsBefore);
        assertThat(repriced).isNotEqualTo(frozen.prices());
        assertThat(second).isEqualTo(new TalksReply(TalksOutcome.REQUEST_LOWERED, 2, 957));
        assertThat(registeredTalks(season).prices()).isEqualTo(frozen.prices());
    }

    @Test
    void aDescentIsRegisteredWithTheLastYearsAndTheLoweredQuota() {
        Season season = seasonAtRound(0);

        TalksReply reply = offer(season, 1, 1000);

        RenewalTalks talks = registeredTalks(season);
        assertThat(reply.outcome()).isEqualTo(TalksOutcome.REQUEST_LOWERED);
        assertThat(reply.years()).isEqualTo(1);
        assertThat(talks.phase()).isEqualTo(NegotiationPhase.OPEN);
        assertThat(talks.lastYears()).isEqualTo(1);
        assertThat(talks.remainingGapPermille()).isEqualTo(500);
        assertThat(talks.patience()).isEqualTo(2);
    }

    @Test
    void anOfferThatDoesNotMoveTheRequestKeepsItAndCostsPatience() {
        Season season = seasonAtRound(0);
        int request = askingPrice.requestFor(desk.talksOf(season, FIRST_PLAYER), 2);

        TalksReply reply = offerPercentOfTheRequest(season, 2, OFFENSIVE_PERCENT);

        assertThat(reply).isEqualTo(new TalksReply(TalksOutcome.REQUEST_HELD, 2, request));
        assertThat(registeredTalks(season).patience()).isEqualTo(1);
    }

    @Test
    void changingTheTermBetweenOffersDoesNotRestartThePatienceNorTheQuota() {
        Season season = seasonAtRound(0);
        offerPercentOfTheRequest(season, 2, NEAR_PERCENT);
        RenewalTalks afterFirst = registeredTalks(season);

        offerPercentOfTheRequest(season, 3, NEAR_PERCENT);

        RenewalTalks afterSecond = registeredTalks(season);
        assertThat(afterFirst.patience()).isEqualTo(2);
        assertThat(afterSecond.patience()).isEqualTo(1);
        assertThat(afterSecond.lastYears()).isEqualTo(3);
        assertThat(afterSecond.remainingGapPermille()).isLessThan(afterFirst.remainingGapPermille());
    }

    @Test
    void whenThePatienceIsOverTheTalksBreakAndRegisterTheRoundToReopenAt() {
        Season season = seasonAtRound(1);
        offerPercentOfTheRequest(season, 2, OFFENSIVE_PERCENT);

        TalksReply reply = offerPercentOfTheRequest(season, 2, OFFENSIVE_PERCENT);

        RenewalTalks talks = registeredTalks(season);
        assertThat(reply).isEqualTo(new TalksReply(TalksOutcome.TALKS_BROKEN, 2, 0));
        assertThat(talks.phase()).isEqualTo(NegotiationPhase.BROKEN);
        assertThat(talks.reopenAfterRounds()).isEqualTo(5);
        assertThat(talks.breaks()).isEqualTo(1);
        assertThat(talks.patience()).isZero();
    }

    @Test
    void brokenTalksRefuseOffersAndReopeningUntilTheFourthRoundAfterTheBreak() {
        Season season = seasonAtRound(0);
        breakTalks(season);
        closeRounds(season, 3);

        TalksReply offerReply = offer(season, 2, 1000);
        TalksReply reopenReply = desk.reopen(season, FIRST_PLAYER);

        assertThat(offerReply).isEqualTo(refusal(TalksOutcome.WAIT_TO_REOPEN));
        assertThat(reopenReply).isEqualTo(refusal(TalksOutcome.WAIT_TO_REOPEN));
        assertThat(registeredTalks(season).phase()).isEqualTo(NegotiationPhase.BROKEN);
    }

    @Test
    void afterFourRoundsAnOfferIsRefusedUntilTheTalksAreReopened() {
        Season season = seasonAtRound(0);
        breakTalks(season);
        closeRounds(season, 4);

        TalksReply reply = offer(season, 2, 1000);

        assertThat(reply).isEqualTo(refusal(TalksOutcome.MUST_REOPEN));
    }

    @Test
    void reopeningRaisesThePricesByTenPercentAndRestartsPatienceAndQuota() {
        Season season = seasonAtRound(0);
        breakTalks(season);
        closeRounds(season, 4);

        TalksReply reply = desk.reopen(season, FIRST_PLAYER);

        RenewalTalks talks = registeredTalks(season);
        assertThat(reply).isEqualTo(new TalksReply(TalksOutcome.TALKS_REOPENED, 2, 1109));
        assertThat(talks.phase()).isEqualTo(NegotiationPhase.OPEN);
        assertThat(talks.remainingGapPermille()).isEqualTo(RenewalTalks.FULL_GAP_PERMILLE);
        assertThat(talks.patience()).isEqualTo(3);
        assertThat(talks.breaks()).isEqualTo(1);
        assertThat(askingPrice.requestFor(talks, 2)).isEqualTo(1109);
        assertThat(askingPrice.minimumFor(talks, 2)).isEqualTo(1034);
    }

    @Test
    void afterReopeningTheOffersAreAnsweredAgainAndConsumeTheRestartedPatience() {
        Season season = seasonAtRound(0);
        breakTalks(season);
        closeRounds(season, 4);
        desk.reopen(season, FIRST_PLAYER);

        TalksReply reply = offer(season, 2, 1000);

        assertThat(reply.outcome()).isEqualTo(TalksOutcome.REQUEST_LOWERED);
        assertThat(registeredTalks(season).patience()).isEqualTo(2);
    }

    @Test
    void aBreakThatCannotBeReopenedBeforeTheEndIsNotReopenableAndNeverWaits() {
        Season lateBreak = seasonAtRound(3);
        Season lastRoundToReopen = seasonAtRound(2);
        breakTalks(lateBreak);
        breakTalks(lastRoundToReopen);

        assertThat(offer(lateBreak, 2, 1000)).isEqualTo(refusal(TalksOutcome.NOT_REOPENABLE));
        assertThat(desk.reopen(lateBreak, FIRST_PLAYER)).isEqualTo(refusal(TalksOutcome.NOT_REOPENABLE));
        assertThat(offer(lastRoundToReopen, 2, 1000)).isEqualTo(refusal(TalksOutcome.NOT_REOPENABLE));
        assertThat(desk.reopen(lastRoundToReopen, FIRST_PLAYER)).isEqualTo(refusal(TalksOutcome.NOT_REOPENABLE));
    }

    @Test
    void aBreakThatReopensJustBeforeTheEndStillWaits() {
        Season season = seasonAtRound(1);
        breakTalks(season);

        TalksReply reply = offer(season, 2, 1000);

        assertThat(reply).isEqualTo(refusal(TalksOutcome.WAIT_TO_REOPEN));
    }

    @Test
    void reopeningTalksThatAreNotBrokenIsRefused() {
        Season withoutOffers = seasonAtRound(0);
        Season withOpenTalks = seasonAtRound(0);
        offer(withOpenTalks, 2, 910);

        TalksReply withoutOffersReply = desk.reopen(withoutOffers, FIRST_PLAYER);
        TalksReply withOpenTalksReply = desk.reopen(withOpenTalks, FIRST_PLAYER);

        assertThat(withoutOffersReply).isEqualTo(refusal(TalksOutcome.NOT_BROKEN));
        assertThat(withOpenTalksReply).isEqualTo(refusal(TalksOutcome.NOT_BROKEN));
        assertThat(withoutOffers.negotiations().isEmpty()).isTrue();
    }

    @Test
    void theThirdBreakClosesTheTalksAndEverythingAfterwardsIsRefused() {
        Season season = seasonAtRound(0);
        registerTalks(season, openTalksOf(season, 1, 2));

        TalksReply closing = offerPercentOfTheRequest(season, 2, OFFENSIVE_PERCENT);
        TalksReply offerAfter = offer(season, 2, 5000);
        TalksReply reopenAfter = desk.reopen(season, FIRST_PLAYER);

        assertThat(closing).isEqualTo(new TalksReply(TalksOutcome.TALKS_CLOSED, 2, 0));
        assertThat(registeredTalks(season).phase()).isEqualTo(NegotiationPhase.CLOSED);
        assertThat(offerAfter).isEqualTo(refusal(TalksOutcome.ALREADY_CLOSED));
        assertThat(reopenAfter).isEqualTo(refusal(TalksOutcome.ALREADY_CLOSED));
        assertThat(contractOfFirstPlayer(season).hasRenewal()).isFalse();
    }

    @Test
    void aPlayerWithoutEnoughYearsLeftIsNotInTalks() {
        Season season = seasonWith(0, new PlayerContract(SALARY, 2));

        assertRefusedEverywhere(season, TalksOutcome.NOT_EXPIRING);
    }

    @Test
    void aPlayerAlreadyRenewedIsNotInTalks() {
        Season season = seasonAtRound(0);
        contractDesk.renew(season, FIRST_PLAYER);

        assertRefusedEverywhere(season, TalksOutcome.ALREADY_RENEWED);
    }

    @Test
    void talksBrokenBeforeTheEndCannotBeReopenedOnceTheSeasonIsOver() {
        Season season = seasonAtRound(0);
        breakTalks(season);
        closeRounds(season, SEASON_ROUNDS);

        TalksReply reply = desk.reopen(season, FIRST_PLAYER);

        assertThat(reply).isEqualTo(refusal(TalksOutcome.NOT_REOPENABLE));
    }

    @Test
    void aSeasonWithoutOpenEconomyHasNoTalks() {
        Season season = new Season(leagueOf(ALPHA), List.of());

        assertRefusedEverywhere(season, TalksOutcome.NO_ECONOMY);
    }

    @Test
    void aSeasonWithoutUserTeamHasNoTalks() {
        League league = leagueOf(null);
        Season season = new Season(league, List.of());
        season.recordEconomy(economyOf(league));

        assertRefusedEverywhere(season, TalksOutcome.NO_ECONOMY);
    }

    @Test
    void anIndexOutsideTheRosterOfTheUserIsRefusedEverywhere() {
        Season season = seasonAtRound(0);
        int rosterSize = season.league().teamNamed(ALPHA).squad().players().size();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> desk.talksOf(season, rosterSize))
                .withMessageContaining("was " + rosterSize);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> desk.offer(season, rosterSize, 2, 900))
                .withMessageContaining("was " + rosterSize);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> desk.reopen(season, -1))
                .withMessageContaining("was -1");
        assertThat(season.negotiations().isEmpty()).isTrue();
    }

    @Test
    void onlyThePlayersOfTheUserAreInTalksAndSigned() {
        Season season = seasonAtRound(0);
        Player ofBravo = season.league().teamNamed(BRAVO).squad().players().getFirst();
        PlayerId bravoId = season.league().idOf(BRAVO, ofBravo.name());

        offer(season, 2, 910);
        offer(season, 2, 1100);

        assertThat(season.economy().contracts().contractOf(bravoId).orElseThrow().hasRenewal()).isFalse();
        assertThat(season.negotiations().talks().entries()).isEmpty();
        assertThat(contractOfFirstPlayer(season).hasRenewal()).isTrue();
    }

    @Test
    void theRegisteredTalksBelongToThePlayerOfTheUserOnly() {
        Season season = seasonAtRound(0);

        offer(season, 2, 910);

        assertThat(season.negotiations().talks().entries().keySet()).containsExactly(firstPlayerId);
    }

    @Test
    void theSameSequenceOfOffersGivesTheSameRepliesAndTheSameState() {
        Season first = seasonAtRound(0);
        Season second = seasonAtRound(0);
        int[] amounts = {910, 500, 880, 800};

        for (int amount : amounts) {
            TalksReply firstReply = offer(first, 2, amount);
            TalksReply secondReply = offer(second, 2, amount);
            assertThat(secondReply).isEqualTo(firstReply);
        }

        assertThat(second.negotiations()).isEqualTo(first.negotiations());
    }

    @Test
    void anAttachedPlayerAllowsOneMoreOfferBeforeBreakingThanANeutralOne() {
        Season neutral = seasonAtRound(0);
        Season attached = seasonAtRound(0);
        recordAttachment(attached, new Attachment(100, 15));

        List<TalksOutcome> neutralOutcomes = outcomesOfNearOffersUntilTheTalksBreak(neutral);
        List<TalksOutcome> attachedOutcomes = outcomesOfNearOffersUntilTheTalksBreak(attached);

        assertThat(neutralOutcomes).hasSize(3).last().isEqualTo(TalksOutcome.TALKS_BROKEN);
        assertThat(attachedOutcomes).hasSize(4).last().isEqualTo(TalksOutcome.TALKS_BROKEN);
    }

    @Test
    void theInitialPatienceOfAnAttachedPlayerIsFourWithTheMoodsGoingDownOneByOne() {
        Season season = seasonAtRound(0);
        recordAttachment(season, new Attachment(100, 15));

        RenewalTalks prospective = desk.talksOf(season, FIRST_PLAYER);
        offerPercentOfTheRequest(season, 2, NEAR_PERCENT);
        RenewalTalks afterFirst = registeredTalks(season);
        offerPercentOfTheRequest(season, 2, NEAR_PERCENT);
        RenewalTalks afterSecond = registeredTalks(season);
        offerPercentOfTheRequest(season, 2, NEAR_PERCENT);
        RenewalTalks afterThird = registeredTalks(season);

        assertThat(prospective.patience()).isEqualTo(4);
        assertThat(prospective.startPatience()).isEqualTo(4);
        assertThat(patienceRule.moodOf(afterFirst.patience())).isEqualTo(TalksMood.AVAILABLE);
        assertThat(patienceRule.moodOf(afterSecond.patience())).isEqualTo(TalksMood.IMPATIENT);
        assertThat(patienceRule.moodOf(afterThird.patience())).isEqualTo(TalksMood.TIRED);
    }

    @Test
    void theMotivesThatAreNotAboutAttachmentDoNotChangeThePatience() {
        Season season = seasonAtRound(0);
        recordTheFirstPlayerAsTopScorer(season);

        RenewalTalks talks = desk.talksOf(season, FIRST_PLAYER);

        int motivesPercent = talks.prices().motives().stream()
                .mapToInt(DemandMotive::percent)
                .sum();
        assertThat(motivesPercent).isGreaterThanOrEqualTo(negotiation.patience().bonusThresholdPoints());
        assertThat(talks.patience()).isEqualTo(negotiation.patience().startPatience());
    }

    @Test
    void reopeningRestartsThePatienceFromTheAttachment() {
        Season season = seasonAtRound(0);
        recordAttachment(season, new Attachment(100, 15));
        breakTalks(season);
        closeRounds(season, 4);

        desk.reopen(season, FIRST_PLAYER);

        RenewalTalks talks = registeredTalks(season);
        assertThat(talks.patience()).isEqualTo(4);
        assertThat(talks.startPatience()).isEqualTo(4);
    }

    @Test
    void theYearsOutsideOneToThreeAndAnOfferNotPositiveAreRefusedWithoutRegisteringAnything() {
        Season season = seasonAtRound(0);

        assertThatIllegalArgumentException().isThrownBy(() -> offer(season, 0, 900));
        assertThatIllegalArgumentException().isThrownBy(() -> offer(season, 4, 900));
        assertThatIllegalArgumentException().isThrownBy(() -> offer(season, 2, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> offer(season, 2, -5));
        assertThat(season.negotiations().isEmpty()).isTrue();
        assertThat(contractOfFirstPlayer(season).hasRenewal()).isFalse();
    }

    @Test
    void aNullSeasonIsRefused() {
        assertThatNullPointerException()
                .isThrownBy(() -> desk.talksOf(null, FIRST_PLAYER))
                .withMessageContaining("season must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> desk.offer(null, FIRST_PLAYER, 2, 900))
                .withMessageContaining("season must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> desk.reopen(null, FIRST_PLAYER))
                .withMessageContaining("season must not be null");
    }

    @Test
    void theCollaboratorsAreRequired() {
        assertThatNullPointerException().isThrownBy(() -> RenewalTalksDesk.of(null, pricesBuilder, responseRule,
                askingPrice, patienceRule, reopeningRule));
        assertThatNullPointerException().isThrownBy(() -> RenewalTalksDesk.of(contractDesk, null, responseRule,
                askingPrice, patienceRule, reopeningRule));
        assertThatNullPointerException().isThrownBy(() -> RenewalTalksDesk.of(contractDesk, pricesBuilder, null,
                askingPrice, patienceRule, reopeningRule));
        assertThatNullPointerException().isThrownBy(() -> RenewalTalksDesk.of(contractDesk, pricesBuilder,
                responseRule, null, patienceRule, reopeningRule));
        assertThatNullPointerException().isThrownBy(() -> RenewalTalksDesk.of(contractDesk, pricesBuilder,
                responseRule, askingPrice, null, reopeningRule));
        assertThatNullPointerException().isThrownBy(() -> RenewalTalksDesk.of(contractDesk, pricesBuilder,
                responseRule, askingPrice, patienceRule, null));
    }

    private void assertRefusedEverywhere(Season season, TalksOutcome expected) {
        LeagueEconomy economyBefore = season.economy();

        TalksReply offerReply = desk.offer(season, FIRST_PLAYER, 2, 1008);
        TalksReply reopenReply = desk.reopen(season, FIRST_PLAYER);

        assertThat(offerReply).isEqualTo(refusal(expected));
        assertThat(reopenReply).isEqualTo(refusal(expected));
        assertThatIllegalStateException()
                .isThrownBy(() -> desk.talksOf(season, FIRST_PLAYER))
                .withMessageContaining(expected.name());
        assertThat(season.negotiations().isEmpty()).isTrue();
        assertThat(season.economy()).isEqualTo(economyBefore);
    }

    private List<TalksOutcome> outcomesOfNearOffersUntilTheTalksBreak(Season season) {
        List<TalksOutcome> outcomes = new ArrayList<>();
        TalksOutcome outcome = null;
        while (outcome != TalksOutcome.TALKS_BROKEN && outcomes.size() < SEASON_ROUNDS) {
            TalksReply reply = offerPercentOfTheRequest(season, 2, NEAR_PERCENT);
            outcome = reply.outcome();
            outcomes.add(outcome);
        }
        return outcomes;
    }

    private TalksReply refusal(TalksOutcome outcome) {
        return new TalksReply(outcome, 0, 0);
    }

    private TalksReply offer(Season season, int years, int amountThousands) {
        return desk.offer(season, FIRST_PLAYER, years, amountThousands);
    }

    private TalksReply offerPercentOfTheRequest(Season season, int years, int percent) {
        RenewalTalks talks = desk.talksOf(season, FIRST_PLAYER);
        int request = askingPrice.requestFor(talks, years);
        int amount = (request * percent + 99) / 100;
        return offer(season, years, amount);
    }

    private void breakTalks(Season season) {
        offerPercentOfTheRequest(season, 2, OFFENSIVE_PERCENT);
        offerPercentOfTheRequest(season, 2, OFFENSIVE_PERCENT);
        assertThat(registeredTalks(season).phase()).isEqualTo(NegotiationPhase.BROKEN);
    }

    private RenewalTalks registeredTalks(Season season) {
        return season.negotiations().talks().talksOf(firstPlayerId).orElseThrow();
    }

    private RenewalTalks openTalksOf(Season season, int patience, int breaks) {
        RenewalPrices prices = desk.talksOf(season, FIRST_PLAYER).prices();
        int startPatience = negotiation.patience().startPatience();
        return new RenewalTalks(NegotiationPhase.OPEN, prices, RenewalTalks.FULL_GAP_PERMILLE, patience,
                startPatience, breaks, 0, TWO_YEARS);
    }

    private void registerTalks(Season season, RenewalTalks talks) {
        SeasonNegotiations negotiations = season.negotiations();
        TalksBook updated = negotiations.talks().with(firstPlayerId, talks);
        season.recordNegotiations(negotiations.withTalks(updated));
    }

    private void recordAttachment(Season season, Attachment attachment) {
        SeasonNegotiations negotiations = season.negotiations();
        AttachmentBook updated = negotiations.attachments().with(firstPlayerId, attachment);
        season.recordNegotiations(negotiations.withAttachments(updated));
    }

    private void recordTheFirstPlayerAsTopScorer(Season season) {
        Map<PlayerId, SeasonTally> entries = new TreeMap<>();
        entries.put(firstPlayerId, new SeasonTally(6, 540, 10, 0, 0));
        season.recordTallies(TallyLedger.of(entries));
    }

    private RenewalPrices repricedWith(Season season, SeasonPodiums podiums) {
        Player player = contractDesk.userPlayerAt(season, FIRST_PLAYER);
        PlayerContract contract = contractOfFirstPlayer(season);
        return pricesBuilder.build(player, contract, podiums, AttachmentBook.EMPTY, firstPlayerId);
    }

    private PlayerContract contractOfFirstPlayer(Season season) {
        return season.economy().contracts().contractOf(firstPlayerId).orElseThrow();
    }

    private Season seasonAtRound(int closedRounds) {
        return seasonWith(closedRounds, new PlayerContract(SALARY, 1));
    }

    private Season seasonWith(int closedRounds, PlayerContract contract) {
        League league = leagueOf(ALPHA);
        Season season = new Season(league, List.of());
        closeRounds(season, closedRounds);
        season.recordEconomy(economyOf(league));
        LeagueEconomy opened = season.economy();
        ContractBook contracts = opened.contracts().with(firstPlayerId, contract);
        season.recordEconomy(opened.withContracts(contracts));
        return season;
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

    private League leagueOf(String userTeam) {
        LeagueGroup upper = TestSquads.groupOfFour("A", 1, ALPHA, BRAVO, "Charlie", "Delta");
        LeagueGroup lower = TestSquads.groupOfFour("B", 1, "Echo", "Foxtrot", "Golf", "Hotel");
        return new League(SEED, List.of(upper, lower), userTeam);
    }

    private LeagueEconomy economyOf(League league) {
        InitialContractGenerator generator = InitialContractGenerator.of(economy, valuer, termRule);
        FirstSeasonEconomyBuilder builder = FirstSeasonEconomyBuilder.of(economy, generator);
        return builder.build(league, league.seed(), FIRST_SEASON);
    }

    private RenewalPricesBuilder pricesBuilder() {
        TermDistanceRule termDistanceRule = TermDistanceRule.of(negotiation.term());
        AttachmentRule attachmentRule = AttachmentRule.of(negotiation.attachment());
        return RenewalPricesBuilder.of(calculator, valuer, termRule, termDistanceRule, attachmentRule,
                negotiation.term());
    }

    private ValueProfile thousandValue() {
        Map<Integer, Integer> youthPremiumByAge = new LinkedHashMap<>();
        youthPremiumByAge.put(22, 10);
        Map<Integer, Integer> ageDiscountByAge = new LinkedHashMap<>();
        ageDiscountByAge.put(Player.MAX_AGE, -10);
        return new ValueProfile(1000, 5000, youthPremiumByAge, ageDiscountByAge, 50);
    }
}
