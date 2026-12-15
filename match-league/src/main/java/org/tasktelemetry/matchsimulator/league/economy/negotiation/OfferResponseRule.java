package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Objects;

public final class OfferResponseRule {

    private static final int FULL_PERCENT = 100;
    private static final int NOTHING_CLOSED_PERCENT = 0;
    private static final int NO_AMOUNT = 0;

    private final OfferProfile offers;
    private final ReopeningProfile reopening;
    private final AskingPriceRule askingPrice;
    private final ReopeningRule reopeningRule;

    private OfferResponseRule(OfferProfile offers, ReopeningProfile reopening, AskingPriceRule askingPrice) {
        this.offers = Objects.requireNonNull(offers, "offer profile must not be null");
        this.reopening = Objects.requireNonNull(reopening, "reopening profile must not be null");
        this.askingPrice = Objects.requireNonNull(askingPrice, "asking price rule must not be null");
        this.reopeningRule = ReopeningRule.of(reopening);
    }

    public static OfferResponseRule of(OfferProfile offers, ReopeningProfile reopening, AskingPriceRule askingPrice) {
        return new OfferResponseRule(offers, reopening, askingPrice);
    }

    public OfferResponse respond(RenewalTalks talks, int years, int offerThousands, int closedRounds) {
        requireOpen(talks);
        requireValidOffer(years, offerThousands);
        RenewalTalks onTerm = talks.withLastYears(years);
        int request = currentRequestOf(onTerm, years);
        if (offerThousands >= request) {
            return signedAt(onTerm, request);
        }
        return answerOfferBelowRequest(onTerm, years, offerThousands, request, closedRounds);
    }

    private OfferResponse answerOfferBelowRequest(RenewalTalks talks, int years, int offerThousands,
            int request, int closedRounds) {
        int remainingGap = remainingGapAfter(talks, offerThousands, request);
        RenewalTalks lowered = talks.withRemainingGap(remainingGap);
        int loweredRequest = currentRequestOf(lowered, years);
        if (offerThousands >= loweredRequest) {
            return signedAt(lowered, loweredRequest);
        }
        int patience = patienceAfter(talks, offerThousands, request);
        if (patience <= 0) {
            return breakTalks(talks, closedRounds);
        }
        RenewalTalks answered = lowered.withPatience(patience);
        TalksOutcome outcome = outcomeOfTheAnswer(talks, lowered);
        return new OfferResponse(outcome, answered, loweredRequest);
    }

    private int currentRequestOf(RenewalTalks talks, int years) {
        return askingPrice.requestFor(talks, years);
    }

    private OfferResponse signedAt(RenewalTalks talks, int amountThousands) {
        return new OfferResponse(TalksOutcome.SIGNED, talks, amountThousands);
    }

    private OfferResponse breakTalks(RenewalTalks talks, int closedRounds) {
        int reopenRound = reopeningRule.reopenAfterRounds(closedRounds);
        RenewalTalks broken = talks.broken(reopenRound);
        if (broken.breaks() > reopening.maxBreaks()) {
            RenewalTalks closed = broken.closed();
            return new OfferResponse(TalksOutcome.TALKS_CLOSED, closed, NO_AMOUNT);
        }
        return new OfferResponse(TalksOutcome.TALKS_BROKEN, broken, NO_AMOUNT);
    }

    private int remainingGapAfter(RenewalTalks talks, int offerThousands, int request) {
        int closedPercent = gapClosedPercentOf(offerThousands, request);
        int keptPercent = FULL_PERCENT - closedPercent;
        long keptProduct = (long) talks.remainingGapPermille() * keptPercent;
        double keptGap = (double) keptProduct / FULL_PERCENT;
        return (int) Math.round(keptGap);
    }

    private int gapClosedPercentOf(int offerThousands, int request) {
        if (reaches(offerThousands, request, offers.closeFromPercent())) {
            return offers.closeGapClosedPercent();
        }
        if (reaches(offerThousands, request, offers.nearFromPercent())) {
            return offers.nearGapClosedPercent();
        }
        return NOTHING_CLOSED_PERCENT;
    }

    private int patienceAfter(RenewalTalks talks, int offerThousands, int request) {
        int cost = patienceCostOf(offerThousands, request);
        int patienceLeft = talks.patience() - cost;
        return Math.max(0, patienceLeft);
    }

    private int patienceCostOf(int offerThousands, int request) {
        if (isOffensive(offerThousands, request)) {
            return offers.offensiveCost();
        }
        return offers.normalCost();
    }

    private boolean isOffensive(int offerThousands, int request) {
        long scaledOffer = (long) offerThousands * FULL_PERCENT;
        long offensiveLimit = (long) request * offers.offensiveBelowPercent();
        return scaledOffer < offensiveLimit;
    }

    private boolean reaches(int offerThousands, int request, int percent) {
        long scaledOffer = (long) offerThousands * FULL_PERCENT;
        long requiredScaled = (long) request * percent;
        return scaledOffer >= requiredScaled;
    }

    private TalksOutcome outcomeOfTheAnswer(RenewalTalks before, RenewalTalks after) {
        boolean gapDropped = after.remainingGapPermille() < before.remainingGapPermille();
        return gapDropped ? TalksOutcome.REQUEST_LOWERED : TalksOutcome.REQUEST_HELD;
    }

    private void requireOpen(RenewalTalks talks) {
        Objects.requireNonNull(talks, "talks must not be null");
        if (!talks.isOpen()) {
            throw new IllegalStateException("offers can be answered only on open talks, found " + talks.phase());
        }
    }

    private void requireValidOffer(int years, int offerThousands) {
        NegotiationValueUtility.requireContractYears("years", years);
        NegotiationValueUtility.requirePositive("offer", offerThousands);
    }
}
