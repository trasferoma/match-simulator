package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;

class OfferResponseRuleTest {

    private static final int CLOSED_ROUNDS = 5;
    private static final int SPEC_YEARS = 2;

    private final NegotiationProfile profile = NegotiationProfile.defaults();
    private final PatienceRule patienceRule = PatienceRule.of(profile.patience());
    private final AskingPriceRule askingPrice = AskingPriceRule.of(profile.reopening());
    private final OfferResponseRule rule = OfferResponseRule.of(profile.offers(), profile.reopening(), askingPrice);

    private RenewalTalks specTalks() {
        return NegotiationSamples.openTalks();
    }

    private RenewalTalks talksWithRange(int minimum, int opening) {
        List<TermPrice> terms = List.of(new TermPrice(1, minimum, opening), new TermPrice(2, minimum, opening),
                new TermPrice(3, minimum, opening));
        RenewalPrices prices = new RenewalPrices(SPEC_YEARS, List.<DemandMotive>of(), terms);
        return new RenewalTalks(NegotiationPhase.OPEN, prices, RenewalTalks.FULL_GAP_PERMILLE, 3, 3, 0, 0,
                SPEC_YEARS);
    }

    private OfferResponse offer(RenewalTalks talks, int offerThousands) {
        return rule.respond(talks, SPEC_YEARS, offerThousands, CLOSED_ROUNDS);
    }

    private RenewalTalks talksAfterBreaks(int breaks) {
        RenewalTalks talks = specTalks();
        for (int count = 0; count < breaks; count++) {
            RenewalTalks broken = talks.broken(10);
            talks = broken.reopened();
        }
        return talks;
    }

    @Test
    void theFirstOfferOfTheSpecificationExampleLowersTheRequestAndCostsOnePatience() {
        OfferResponse response = offer(specTalks(), 910);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.REQUEST_LOWERED);
        assertThat(response.amountThousands()).isEqualTo(974);
        assertThat(response.talks().patience()).isEqualTo(2);
        assertThat(response.talks().remainingGapPermille()).isEqualTo(500);
        assertThat(patienceRule.moodOf(response.talks().patience())).isEqualTo(TalksMood.IMPATIENT);
    }

    @Test
    void theSecondOfferOfTheSpecificationExampleLowersTheRequestAgainAndLeavesTheTiredMood() {
        OfferResponse first = offer(specTalks(), 910);

        OfferResponse second = offer(first.talks(), 880);

        assertThat(second.outcome()).isEqualTo(TalksOutcome.REQUEST_LOWERED);
        assertThat(second.amountThousands()).isEqualTo(957);
        assertThat(second.talks().patience()).isEqualTo(1);
        assertThat(patienceRule.moodOf(second.talks().patience())).isEqualTo(TalksMood.TIRED);
    }

    @Test
    void anOfferAboveTheCurrentRequestSignsAtTheCurrentRequest() {
        OfferResponse first = offer(specTalks(), 910);
        OfferResponse second = offer(first.talks(), 880);

        OfferResponse third = offer(second.talks(), 960);

        assertThat(third.outcome()).isEqualTo(TalksOutcome.SIGNED);
        assertThat(third.amountThousands()).isEqualTo(957);
    }

    @Test
    void anOfferEqualToTheCurrentRequestSignsWithoutSpendingPatience() {
        OfferResponse response = offer(specTalks(), 1008);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.SIGNED);
        assertThat(response.amountThousands()).isEqualTo(1008);
        assertThat(response.talks().patience()).isEqualTo(3);
        assertThat(response.talks().remainingGapPermille()).isEqualTo(1000);
    }

    @Test
    void anOfferAboveTheRequestSignsAtTheRequestAndNotAtTheOffer() {
        OfferResponse response = offer(specTalks(), 1200);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.SIGNED);
        assertThat(response.amountThousands()).isEqualTo(1008);
        assertThat(response.talks().patience()).isEqualTo(3);
    }

    @Test
    void anOfferBelowTheRequestButAboveTheLoweredRequestSignsAtTheLoweredRequest() {
        OfferResponse response = offer(specTalks(), 1000);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.SIGNED);
        assertThat(response.amountThousands()).isEqualTo(974);
    }

    @Test
    void theLoweredRequestIsTheSigningPriceWhenTheOfferIsBetweenTheTwoRequests() {
        OfferResponse response = offer(specTalks(), 980);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.SIGNED);
        assertThat(response.amountThousands()).isEqualTo(974);
    }

    @Test
    void anOffensiveOfferAfterTwoLoweringsBreaksTheTalksAtTheReopeningRound() {
        OfferResponse first = offer(specTalks(), 910);
        OfferResponse second = offer(first.talks(), 880);

        OfferResponse third = offer(second.talks(), 500);

        assertThat(third.outcome()).isEqualTo(TalksOutcome.TALKS_BROKEN);
        assertThat(third.talks().phase()).isEqualTo(NegotiationPhase.BROKEN);
        assertThat(third.talks().reopenAfterRounds()).isEqualTo(CLOSED_ROUNDS + 4);
        assertThat(third.talks().breaks()).isEqualTo(1);
        assertThat(third.talks().remainingGapPermille()).isEqualTo(250);
        assertThat(third.amountThousands()).isZero();
    }

    @Test
    void anOffensiveFirstOfferCostsTwoPatienceAndDoesNotLowerTheRequest() {
        OfferResponse response = offer(specTalks(), 500);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.REQUEST_HELD);
        assertThat(response.amountThousands()).isEqualTo(1008);
        assertThat(response.talks().patience()).isEqualTo(1);
        assertThat(response.talks().remainingGapPermille()).isEqualTo(1000);
    }

    @Test
    void sixtyPercentExactIsNotOffensiveAndFiftyNinePercentIs() {
        RenewalTalks talks = talksWithRange(950, 1000);

        OfferResponse offensive = offer(talks, 599);
        OfferResponse notOffensive = offer(talks, 600);

        assertThat(offensive.talks().patience()).isEqualTo(1);
        assertThat(offensive.outcome()).isEqualTo(TalksOutcome.REQUEST_HELD);
        assertThat(offensive.amountThousands()).isEqualTo(1000);
        assertThat(notOffensive.talks().patience()).isEqualTo(2);
        assertThat(notOffensive.outcome()).isEqualTo(TalksOutcome.REQUEST_HELD);
        assertThat(notOffensive.amountThousands()).isEqualTo(1000);
    }

    @Test
    void ninetyPercentExactClosesHalfOfTheGap() {
        RenewalTalks talks = talksWithRange(950, 1000);

        OfferResponse response = offer(talks, 900);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.REQUEST_LOWERED);
        assertThat(response.talks().remainingGapPermille()).isEqualTo(500);
        assertThat(response.amountThousands()).isEqualTo(975);
    }

    @Test
    void justBelowNinetyPercentClosesOnlyAQuarterOfTheGap() {
        RenewalTalks talks = talksWithRange(950, 1000);

        OfferResponse response = offer(talks, 899);

        assertThat(response.talks().remainingGapPermille()).isEqualTo(750);
        assertThat(response.amountThousands()).isEqualTo(988);
    }

    @Test
    void seventyFivePercentExactClosesAQuarterOfTheGap() {
        RenewalTalks talks = talksWithRange(950, 1000);

        OfferResponse response = offer(talks, 750);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.REQUEST_LOWERED);
        assertThat(response.talks().remainingGapPermille()).isEqualTo(750);
        assertThat(response.amountThousands()).isEqualTo(988);
        assertThat(response.talks().patience()).isEqualTo(2);
    }

    @Test
    void justBelowSeventyFivePercentClosesNothingAndStillCostsOnePatience() {
        RenewalTalks talks = talksWithRange(950, 1000);

        OfferResponse response = offer(talks, 749);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.REQUEST_HELD);
        assertThat(response.talks().remainingGapPermille()).isEqualTo(1000);
        assertThat(response.amountThousands()).isEqualTo(1000);
        assertThat(response.talks().patience()).isEqualTo(2);
    }

    @Test
    void whenThePatienceReachesZeroTheTalksBreakWithoutLoweringTheRequest() {
        RenewalTalks tired = specTalks().withPatience(1);

        OfferResponse response = offer(tired, 910);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.TALKS_BROKEN);
        assertThat(response.talks().remainingGapPermille()).isEqualTo(1000);
        assertThat(response.talks().patience()).isZero();
    }

    @Test
    void anOffensiveOfferWithOnePatienceLeftBreaksTheTalks() {
        RenewalTalks tired = specTalks().withPatience(1);

        OfferResponse response = offer(tired, 500);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.TALKS_BROKEN);
    }

    @Test
    void theReopeningRoundIsTheClosedRoundsPlusTheWait() {
        RenewalTalks tired = specTalks().withPatience(1);

        OfferResponse response = rule.respond(tired, SPEC_YEARS, 910, 12);

        assertThat(response.talks().reopenAfterRounds()).isEqualTo(16);
    }

    @Test
    void theSecondBreakBreaksTheTalksAndDoesNotCloseThem() {
        RenewalTalks reopenedOnce = talksAfterBreaks(1).withPatience(1);

        OfferResponse response = offer(reopenedOnce, 500);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.TALKS_BROKEN);
        assertThat(response.talks().breaks()).isEqualTo(2);
    }

    @Test
    void theThirdBreakClosesTheTalks() {
        RenewalTalks reopenedTwice = talksAfterBreaks(2).withPatience(1);

        OfferResponse response = offer(reopenedTwice, 500);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.TALKS_CLOSED);
        assertThat(response.talks().phase()).isEqualTo(NegotiationPhase.CLOSED);
        assertThat(response.talks().breaks()).isEqualTo(3);
        assertThat(response.amountThousands()).isZero();
    }

    @Test
    void aPlayerAttachedToTheTeamHasFourPatienceAndGivesOneMoreOffer() {
        int attachedPatience = patienceRule.initialFor(-5);
        RenewalTalks attached = new RenewalTalks(NegotiationPhase.OPEN, NegotiationSamples
                .pricesOfTheSpecificationExample(), RenewalTalks.FULL_GAP_PERMILLE, attachedPatience,
                attachedPatience, 0, 0, SPEC_YEARS);

        OfferResponse first = offer(attached, 910);
        OfferResponse second = offer(first.talks(), 880);

        assertThat(attachedPatience).isEqualTo(4);
        assertThat(first.talks().patience()).isEqualTo(3);
        assertThat(patienceRule.moodOf(first.talks().patience())).isEqualTo(TalksMood.AVAILABLE);
        assertThat(second.talks().patience()).isEqualTo(2);
        assertThat(patienceRule.moodOf(second.talks().patience())).isEqualTo(TalksMood.IMPATIENT);
    }

    @Test
    void theReopeningOfAnAttachedPlayerRestartsFromFourPatience() {
        int attachedPatience = patienceRule.initialFor(-5);
        RenewalTalks attached = new RenewalTalks(NegotiationPhase.OPEN, NegotiationSamples
                .pricesOfTheSpecificationExample(), RenewalTalks.FULL_GAP_PERMILLE, 1, attachedPatience, 0, 0,
                SPEC_YEARS);

        OfferResponse broken = offer(attached, 500);
        RenewalTalks reopened = broken.talks().reopened();

        assertThat(broken.outcome()).isEqualTo(TalksOutcome.TALKS_BROKEN);
        assertThat(reopened.patience()).isEqualTo(4);
    }

    @Test
    void afterAReopeningThePricesRiseByTenPercentTheGapRestartsAndThePatienceFollowsTheAttachment() {
        int outgrownPatience = patienceRule.initialFor(5);
        RenewalTalks reopened = talksAfterBreaks(1).withPatience(outgrownPatience);

        OfferResponse response = offer(reopened, 1000);

        assertThat(outgrownPatience).isEqualTo(2);
        assertThat(askingPrice.requestFor(reopened, SPEC_YEARS)).isEqualTo(1109);
        assertThat(response.outcome()).isEqualTo(TalksOutcome.REQUEST_LOWERED);
        assertThat(response.amountThousands()).isEqualTo(1072);
        assertThat(response.talks().patience()).isEqualTo(1);
    }

    @Test
    void changingTheTermKeepsTheRemainingGapAndTheSpentPatience() {
        RenewalTalks lowered = offer(specTalks(), 910).talks();

        OfferResponse response = rule.respond(lowered, 1, 1000, CLOSED_ROUNDS);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.REQUEST_LOWERED);
        assertThat(response.amountThousands()).isEqualTo(1041);
        assertThat(response.talks().lastYears()).isEqualTo(1);
        assertThat(response.talks().remainingGapPermille()).isEqualTo(250);
        assertThat(response.talks().patience()).isEqualTo(1);
    }

    @Test
    void theLastYearsFollowTheTermOfTheOffer() {
        OfferResponse held = rule.respond(specTalks(), 3, 500, CLOSED_ROUNDS);

        assertThat(held.talks().lastYears()).isEqualTo(3);
    }

    @Test
    void theSameOfferInTheSameStateGivesTheSameResponseAndChangesNothing() {
        RenewalTalks talks = specTalks();

        OfferResponse first = offer(talks, 910);
        OfferResponse second = offer(talks, 910);

        assertThat(second).isEqualTo(first);
        assertThat(talks).isEqualTo(specTalks());
    }

    @Test
    void yearsOutsideOneToThreeAreRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> rule.respond(specTalks(), 0, 900, CLOSED_ROUNDS))
                .withMessageContaining("years");
        assertThatIllegalArgumentException().isThrownBy(() -> rule.respond(specTalks(), 4, 900, CLOSED_ROUNDS))
                .withMessageContaining("years");
    }

    @Test
    void anOfferThatIsNotPositiveIsRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> offer(specTalks(), 0))
                .withMessageContaining("offer");
        assertThatIllegalArgumentException().isThrownBy(() -> offer(specTalks(), -10))
                .withMessageContaining("offer");
    }

    @Test
    void talksThatAreNotOpenAreRejected() {
        RenewalTalks broken = specTalks().broken(9);
        RenewalTalks closed = broken.closed();

        assertThatIllegalStateException().isThrownBy(() -> offer(broken, 900)).withMessageContaining("open talks");
        assertThatIllegalStateException().isThrownBy(() -> offer(closed, 900)).withMessageContaining("open talks");
    }

    @Test
    void missingCollaboratorsAreRejected() {
        assertThatNullPointerException().isThrownBy(() -> offer(null, 900));
        assertThatNullPointerException().isThrownBy(() -> OfferResponseRule.of(null, profile.reopening(),
                askingPrice));
    }
}
