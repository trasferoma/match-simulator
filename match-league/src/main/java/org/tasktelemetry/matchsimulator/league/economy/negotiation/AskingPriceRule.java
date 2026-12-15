package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Objects;

public final class AskingPriceRule {

    private static final int FULL_PERCENT = 100;

    private final ReopeningProfile profile;

    private AskingPriceRule(ReopeningProfile profile) {
        this.profile = Objects.requireNonNull(profile, "reopening profile must not be null");
    }

    public static AskingPriceRule of(ReopeningProfile profile) {
        return new AskingPriceRule(profile);
    }

    public int minimumFor(RenewalTalks talks, int years) {
        TermPrice term = termOf(talks, years);
        return raisedByBreaks(term.minimumThousands(), talks.breaks());
    }

    public int requestFor(RenewalTalks talks, int years) {
        TermPrice term = termOf(talks, years);
        int minimum = raisedByBreaks(term.minimumThousands(), talks.breaks());
        int opening = raisedByBreaks(term.openingRequestThousands(), talks.breaks());
        int fullGap = opening - minimum;
        int remainingGap = roundedShare(fullGap, talks.remainingGapPermille(), RenewalTalks.FULL_GAP_PERMILLE);
        return minimum + remainingGap;
    }

    private TermPrice termOf(RenewalTalks talks, int years) {
        Objects.requireNonNull(talks, "talks must not be null");
        return talks.prices().priceFor(years);
    }

    private int raisedByBreaks(int thousands, int breaks) {
        int percent = FULL_PERCENT + profile.risePercentPerBreak() * breaks;
        return roundedShare(thousands, percent, FULL_PERCENT);
    }

    private int roundedShare(int amount, int numerator, int denominator) {
        long product = (long) amount * numerator;
        double share = (double) product / denominator;
        return (int) Math.round(share);
    }
}
