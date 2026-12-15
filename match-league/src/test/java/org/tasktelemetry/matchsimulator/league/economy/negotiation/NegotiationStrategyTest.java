package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.function.IntBinaryOperator;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;

class NegotiationStrategyTest {

    private static final int YEARS = 2;
    private static final int CLOSED_ROUNDS = 5;
    private static final int TURN_LIMIT = 20;
    private static final int FULL_PERCENT = 100;
    private static final int GENEROUS_PERCENT = 90;
    private static final int OFFENSIVE_PERCENT = 60;

    private static final List<int[]> LISTINGS = List.of(
            new int[] {940, 1008},
            new int[] {500, 1000},
            new int[] {800, 1000},
            new int[] {950, 1000},
            new int[] {990, 1000},
            new int[] {1020, 1104},
            new int[] {100, 150},
            new int[] {3000, 6000});
    private static final List<Integer> ATTACHMENT_POINTS = List.of(-10, -5, -4, 0, 4, 5, 10);

    private record Result(TalksOutcome outcome, int amount, int lastRequest, int turns) {
    }

    private final NegotiationProfile profile = NegotiationProfile.defaults();
    private final PatienceRule patienceRule = PatienceRule.of(profile.patience());
    private final AskingPriceRule askingPrice = AskingPriceRule.of(profile.reopening());
    private final OfferResponseRule rule = OfferResponseRule.of(profile.offers(), profile.reopening(), askingPrice);

    private RenewalTalks talksOf(int[] listing, int attachmentPoints) {
        List<TermPrice> terms = List.of(new TermPrice(1, listing[0], listing[1]),
                new TermPrice(2, listing[0], listing[1]), new TermPrice(3, listing[0], listing[1]));
        RenewalPrices prices = new RenewalPrices(YEARS, List.<DemandMotive>of(), terms);
        int patience = patienceRule.initialFor(attachmentPoints);
        return new RenewalTalks(NegotiationPhase.OPEN, prices, RenewalTalks.FULL_GAP_PERMILLE, patience, patience,
                0, 0, YEARS);
    }

    private int roundedUpPercentOf(int request, int percent) {
        return (request * percent + FULL_PERCENT - 1) / FULL_PERCENT;
    }

    private int justBelowPercentOf(int request, int percent) {
        return (request * percent - 1) / FULL_PERCENT;
    }

    private Result negotiate(RenewalTalks start, IntBinaryOperator offerFor, int percent) {
        RenewalTalks talks = start;
        int request = askingPrice.requestFor(talks, YEARS);
        for (int turn = 1; turn <= TURN_LIMIT; turn++) {
            int offerThousands = offerFor.applyAsInt(request, percent);
            OfferResponse response = rule.respond(talks, YEARS, offerThousands, CLOSED_ROUNDS);
            if (response.outcome() != TalksOutcome.REQUEST_LOWERED
                    && response.outcome() != TalksOutcome.REQUEST_HELD) {
                return new Result(response.outcome(), response.amountThousands(), request, turn);
            }
            talks = response.talks();
            request = response.amountThousands();
        }
        throw new AssertionError("the negotiation never ended");
    }

    private Result alwaysGenerous(RenewalTalks start) {
        return negotiate(start, this::roundedUpPercentOf, GENEROUS_PERCENT);
    }

    private Result alwaysOffensive(RenewalTalks start) {
        return negotiate(start, this::justBelowPercentOf, OFFENSIVE_PERCENT);
    }

    @Test
    void offeringNinetyPercentEveryTurnNeverCostsMoreThanAcceptingAtOnceAndNeverGoesBelowTheMinimum() {
        for (int[] listing : LISTINGS) {
            for (int points : ATTACHMENT_POINTS) {
                RenewalTalks talks = talksOf(listing, points);
                Result result = alwaysGenerous(talks);
                assertThat(result.outcome()).isIn(TalksOutcome.SIGNED, TalksOutcome.TALKS_BROKEN);
                assertThat(result.lastRequest()).isGreaterThanOrEqualTo(listing[0]);
                if (result.outcome() == TalksOutcome.SIGNED) {
                    assertThat(result.amount()).isBetween(listing[0], listing[1]);
                }
            }
        }
    }

    @Test
    void offeringNinetyPercentEveryTurnOnAWideListingSignsBelowTheOpeningRequest() {
        int[] wideListing = {500, 1000};
        RenewalTalks talks = talksOf(wideListing, 0);

        Result result = alwaysGenerous(talks);

        assertThat(result.outcome()).isEqualTo(TalksOutcome.SIGNED);
        assertThat(result.amount()).isLessThan(wideListing[1]);
    }

    @Test
    void offeringNinetyPercentEveryTurnOnATightListingEndsInABreakBeforeAnyBargain() {
        int[] tightListing = {950, 1000};
        RenewalTalks talks = talksOf(tightListing, 0);

        Result result = alwaysGenerous(talks);

        assertThat(result.outcome()).isEqualTo(TalksOutcome.TALKS_BROKEN);
        assertThat(result.lastRequest()).isGreaterThan(tightListing[0]);
    }

    @Test
    void offeringOffensiveAmountsAlwaysBreaksTheTalksBeforeTheRequestReachesTheMinimum() {
        for (int[] listing : LISTINGS) {
            for (int points : ATTACHMENT_POINTS) {
                RenewalTalks talks = talksOf(listing, points);
                Result result = alwaysOffensive(talks);
                assertThat(result.outcome()).isEqualTo(TalksOutcome.TALKS_BROKEN);
                assertThat(result.lastRequest()).isEqualTo(listing[1]);
                assertThat(result.lastRequest()).isGreaterThan(listing[0]);
            }
        }
    }

    @Test
    void anAttachedPlayerHasAtLeastAsMuchPatienceAsANeutralOne() {
        for (int[] listing : LISTINGS) {
            RenewalTalks neutral = talksOf(listing, 0);
            RenewalTalks attached = talksOf(listing, -5);
            assertThat(attached.patience()).isGreaterThanOrEqualTo(neutral.patience());
        }
    }

    @Test
    void anAttachedPlayerNeverEndsWithAWorsePriceThanANeutralOneOnTheSameListing() {
        for (int[] listing : LISTINGS) {
            Result neutral = alwaysGenerous(talksOf(listing, 0));
            Result attached = alwaysGenerous(talksOf(listing, -5));
            assertAttachedNotWorse(attached, neutral);
        }
    }

    private void assertAttachedNotWorse(Result attached, Result neutral) {
        if (neutral.outcome() == TalksOutcome.SIGNED) {
            assertThat(attached.outcome()).isEqualTo(TalksOutcome.SIGNED);
            assertThat(attached.amount()).isLessThanOrEqualTo(neutral.amount());
        }
        assertThat(attached.turns()).isGreaterThanOrEqualTo(neutral.turns());
    }
}
