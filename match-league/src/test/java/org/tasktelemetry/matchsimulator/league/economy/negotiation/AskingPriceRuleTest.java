package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AskingPriceRuleTest {

    private static final int FIRST_YEAR = 1;
    private static final int LAST_YEAR = 3;

    private final AskingPriceRule rule = AskingPriceRule.of(NegotiationProfile.defaults().reopening());

    private RenewalTalks talksWithGap(int gapPermille) {
        return NegotiationSamples.openTalks().withRemainingGap(gapPermille);
    }

    private RenewalTalks talksAfterBreaks(int breaks) {
        RenewalTalks talks = NegotiationSamples.openTalks();
        for (int count = 0; count < breaks; count++) {
            RenewalTalks broken = talks.broken(10);
            talks = broken.reopened();
        }
        return talks;
    }

    @Test
    void theFullGapAsksTheOpeningRequestOfTheTerm() {
        RenewalTalks talks = talksWithGap(1000);

        assertThat(rule.requestFor(talks, 2)).isEqualTo(1008);
        assertThat(rule.requestFor(talks, 1)).isEqualTo(1104);
        assertThat(rule.requestFor(talks, 3)).isEqualTo(1104);
    }

    @Test
    void noGapLeftAsksTheMinimumOfTheTerm() {
        RenewalTalks talks = talksWithGap(0);

        assertThat(rule.requestFor(talks, 2)).isEqualTo(940);
        assertThat(rule.requestFor(talks, 1)).isEqualTo(1020);
        assertThat(rule.requestFor(talks, 3)).isEqualTo(1020);
    }

    @Test
    void theMinimumIsTheMinimumOfTheListingBeforeAnyBreak() {
        RenewalTalks talks = talksWithGap(1000);

        assertThat(rule.minimumFor(talks, 2)).isEqualTo(940);
        assertThat(rule.minimumFor(talks, 1)).isEqualTo(1020);
        assertThat(rule.minimumFor(talks, 3)).isEqualTo(1020);
    }

    @Test
    void halfTheGapLeftAsksTheMinimumPlusHalfTheDistance() {
        RenewalTalks talks = talksWithGap(500);

        assertThat(rule.requestFor(talks, 2)).isEqualTo(974);
        assertThat(rule.requestFor(talks, 1)).isEqualTo(1062);
    }

    @Test
    void theSameRemainingGapGivesTheSameRatioForEveryTerm() {
        RenewalTalks talks = talksWithGap(250);

        int twoYearsShare = rule.requestFor(talks, 2) - rule.minimumFor(talks, 2);
        int oneYearShare = rule.requestFor(talks, 1) - rule.minimumFor(talks, 1);
        int threeYearsShare = rule.requestFor(talks, 3) - rule.minimumFor(talks, 3);

        assertThat(twoYearsShare).isEqualTo(17);
        assertThat(oneYearShare).isEqualTo(21);
        assertThat(threeYearsShare).isEqualTo(21);
    }

    @Test
    void aHalfIsRoundedUp() {
        RenewalTalks talks = talksWithGap(250);

        assertThat(rule.requestFor(talks, 2)).isEqualTo(957);
        assertThat(rule.requestFor(talksWithGap(125), 2)).isEqualTo(949);
    }

    @Test
    void afterOneBreakTheMinimumAndTheOpeningRiseByTenPercent() {
        RenewalTalks talks = talksAfterBreaks(1);

        assertThat(rule.minimumFor(talks, 2)).isEqualTo(1034);
        assertThat(rule.requestFor(talks, 2)).isEqualTo(1109);
    }

    @Test
    void afterTwoBreaksTheRiseIsTwentyPercentOnTheFrozenListingAndNotCompounded() {
        RenewalTalks talks = talksAfterBreaks(2);

        assertThat(rule.minimumFor(talks, 2)).isEqualTo(1128);
        assertThat(rule.requestFor(talks, 2)).isEqualTo(1210);
    }

    @Test
    void theRequestIsNeverBelowTheMinimumAndNeverRisesWhenTheGapShrinks() {
        for (int breaks = 0; breaks <= 2; breaks++) {
            for (int years = FIRST_YEAR; years <= LAST_YEAR; years++) {
                assertRequestStaysAboveTheMinimumAndFalls(talksAfterBreaks(breaks), years);
            }
        }
    }

    private void assertRequestStaysAboveTheMinimumAndFalls(RenewalTalks talks, int years) {
        int minimum = rule.minimumFor(talks, years);
        int previousRequest = Integer.MAX_VALUE;
        for (int gap = RenewalTalks.FULL_GAP_PERMILLE; gap >= 0; gap--) {
            RenewalTalks shrunk = talks.withRemainingGap(gap);
            int request = rule.requestFor(shrunk, years);
            assertThat(request).isGreaterThanOrEqualTo(minimum);
            assertThat(request).isLessThanOrEqualTo(previousRequest);
            previousRequest = request;
        }
    }
}
