package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class NegotiationProfileTest {

    private static final List<Integer> DEFAULT_STEPS = List.of(100, 95, 90, 80, 70);

    private static OfferProfile offersWith(int offensiveBelow, int offensiveCost, int normalCost, int closeFrom,
            int closeClosed, int nearFrom, int nearClosed, List<Integer> steps) {
        return new OfferProfile(offensiveBelow, offensiveCost, normalCost, closeFrom, closeClosed, nearFrom,
                nearClosed, steps);
    }

    @Test
    void theDefaultPatienceIsThreeWithAPlusOrMinusOneAtFivePoints() {
        PatienceProfile patience = NegotiationProfile.defaults().patience();

        assertThat(patience.startPatience()).isEqualTo(3);
        assertThat(patience.attachedBonus()).isEqualTo(1);
        assertThat(patience.outgrownPenalty()).isEqualTo(1);
        assertThat(patience.bonusThresholdPoints()).isEqualTo(5);
        assertThat(patience.impatientAt()).isEqualTo(2);
        assertThat(patience.tiredAt()).isEqualTo(1);
    }

    @Test
    void theDefaultOffersAreTheOnesOfTheSpecification() {
        OfferProfile offers = NegotiationProfile.defaults().offers();

        assertThat(offers.offensiveBelowPercent()).isEqualTo(60);
        assertThat(offers.offensiveCost()).isEqualTo(2);
        assertThat(offers.normalCost()).isEqualTo(1);
        assertThat(offers.closeFromPercent()).isEqualTo(90);
        assertThat(offers.closeGapClosedPercent()).isEqualTo(50);
        assertThat(offers.nearFromPercent()).isEqualTo(75);
        assertThat(offers.nearGapClosedPercent()).isEqualTo(25);
        assertThat(offers.offerStepsPercent()).containsExactly(100, 95, 90, 80, 70);
    }

    @Test
    void theDefaultReopeningWaitsFourRoundsRisesTenPercentAndAllowsTwoBreaks() {
        ReopeningProfile reopening = NegotiationProfile.defaults().reopening();

        assertThat(reopening.waitRounds()).isEqualTo(4);
        assertThat(reopening.risePercentPerBreak()).isEqualTo(10);
        assertThat(reopening.maxBreaks()).isEqualTo(2);
    }

    @Test
    void theDefaultTermDistanceIsEightPointsPerYearWithAnEightyPercentFloor() {
        TermDistanceProfile term = NegotiationProfile.defaults().term();

        assertThat(term.pointsPerYearOfDistance()).isEqualTo(8);
        assertThat(term.floorPercentOfValue()).isEqualTo(80);
    }

    @Test
    void theDefaultAttachmentIsTheOneOfTheSpecification() {
        AttachmentProfile attachment = NegotiationProfile.defaults().attachment();

        assertThat(attachment.neutralPlayedPercent()).isEqualTo(50);
        assertThat(attachment.playedMaxPoints()).isEqualTo(5);
        assertThat(attachment.comfortableLevelGapPercent()).isEqualTo(5);
        assertThat(attachment.outgrownLevelGapPercent()).isEqualTo(25);
        assertThat(attachment.levelMaxPoints()).isEqualTo(5);
        assertThat(attachment.minutesPerRound()).isEqualTo(90);
    }

    @Test
    void theProfileGroupsMustNotBeNull() {
        NegotiationProfile defaults = NegotiationProfile.defaults();

        assertThatNullPointerException()
                .isThrownBy(() -> new NegotiationProfile(null, defaults.offers(), defaults.reopening(),
                        defaults.term(), defaults.attachment()))
                .withMessageContaining("patience profile");
        assertThatNullPointerException()
                .isThrownBy(() -> new NegotiationProfile(defaults.patience(), defaults.offers(),
                        defaults.reopening(), defaults.term(), null))
                .withMessageContaining("attachment profile");
    }

    @Test
    void thePatienceValuesMustBePositiveAndTiredBelowImpatient() {
        assertThatIllegalArgumentException().isThrownBy(() -> new PatienceProfile(0, 1, 1, 5, 2, 1))
                .withMessageContaining("start patience");
        assertThatIllegalArgumentException().isThrownBy(() -> new PatienceProfile(3, 0, 1, 5, 2, 1))
                .withMessageContaining("attached bonus");
        assertThatIllegalArgumentException().isThrownBy(() -> new PatienceProfile(3, 1, 0, 5, 2, 1))
                .withMessageContaining("outgrown penalty");
        assertThatIllegalArgumentException().isThrownBy(() -> new PatienceProfile(3, 1, 1, 0, 2, 1))
                .withMessageContaining("bonus threshold points");
        assertThatIllegalArgumentException().isThrownBy(() -> new PatienceProfile(3, 1, 1, 5, 2, 0))
                .withMessageContaining("tired at");
        assertThatIllegalArgumentException().isThrownBy(() -> new PatienceProfile(3, 1, 1, 5, 1, 1))
                .withMessageContaining("impatient at");
    }

    @Test
    void theOfferThresholdsMustGrowFromOffensiveToNearToCloseUpToAHundred() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(0, 2, 1, 90, 50, 75, 25, DEFAULT_STEPS))
                .withMessageContaining("offensive below percent");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(75, 2, 1, 90, 50, 75, 25, DEFAULT_STEPS))
                .withMessageContaining("thresholds");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 2, 1, 75, 50, 75, 25, DEFAULT_STEPS))
                .withMessageContaining("thresholds");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 2, 1, 101, 50, 75, 25, DEFAULT_STEPS))
                .withMessageContaining("thresholds");
    }

    @Test
    void theOfferCostsMustBePositiveAndTheOffensiveOneNotBelowTheNormalOne() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 2, 0, 90, 50, 75, 25, DEFAULT_STEPS))
                .withMessageContaining("normal cost");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 1, 2, 90, 50, 75, 25, DEFAULT_STEPS))
                .withMessageContaining("offensive cost");
    }

    @Test
    void theClosedGapsMustBePositiveAndTheCloseOneNotBelowTheNearOne() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 2, 1, 90, 50, 75, 0, DEFAULT_STEPS))
                .withMessageContaining("near gap closed percent");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 2, 1, 90, 20, 75, 25, DEFAULT_STEPS))
                .withMessageContaining("close gap closed percent");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 2, 1, 90, 101, 75, 25, DEFAULT_STEPS))
                .withMessageContaining("close gap closed percent");
    }

    @Test
    void theOfferStepsStartAtAHundredAndDecreaseStrictly() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 2, 1, 90, 50, 75, 25, List.of()))
                .withMessageContaining("start at 100");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 2, 1, 90, 50, 75, 25, List.of(95, 90)))
                .withMessageContaining("start at 100");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 2, 1, 90, 50, 75, 25, List.of(100, 90, 90)))
                .withMessageContaining("strictly decreasing");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 2, 1, 90, 50, 75, 25, List.of(100, 80, 90)))
                .withMessageContaining("strictly decreasing");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> offersWith(60, 2, 1, 90, 50, 75, 25, List.of(100, 50, 0)))
                .withMessageContaining("strictly decreasing");
    }

    @Test
    void theOfferStepsAreCopiedAndCannotBeChangedFromOutside() {
        List<Integer> steps = new ArrayList<>(DEFAULT_STEPS);
        OfferProfile offers = offersWith(60, 2, 1, 90, 50, 75, 25, steps);

        steps.clear();

        assertThat(offers.offerStepsPercent()).containsExactly(100, 95, 90, 80, 70);
        assertThatThrownBy(() -> offers.offerStepsPercent().add(60))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatNullPointerException().isThrownBy(() -> offersWith(60, 2, 1, 90, 50, 75, 25, null));
    }

    @Test
    void theReopeningValuesMustBePositiveAndTheMaximumBreaksNotNegative() {
        assertThatIllegalArgumentException().isThrownBy(() -> new ReopeningProfile(0, 10, 2))
                .withMessageContaining("wait rounds");
        assertThatIllegalArgumentException().isThrownBy(() -> new ReopeningProfile(4, 0, 2))
                .withMessageContaining("rise percent per break");
        assertThatIllegalArgumentException().isThrownBy(() -> new ReopeningProfile(4, 10, -1))
                .withMessageContaining("max breaks");
        assertThat(new ReopeningProfile(4, 10, 0).maxBreaks()).isZero();
    }

    @Test
    void theTermDistanceValuesMustBePositiveAndTheFloorAtMostAHundredPercent() {
        assertThatIllegalArgumentException().isThrownBy(() -> new TermDistanceProfile(0, 80))
                .withMessageContaining("points per year of distance");
        assertThatIllegalArgumentException().isThrownBy(() -> new TermDistanceProfile(8, 0))
                .withMessageContaining("floor percent of value");
        assertThatIllegalArgumentException().isThrownBy(() -> new TermDistanceProfile(8, 101))
                .withMessageContaining("at most 100");
    }

    @Test
    void theAttachmentValuesMustBePositiveWithTheLevelThresholdsInOrder() {
        assertThatIllegalArgumentException().isThrownBy(() -> new AttachmentProfile(0, 5, 5, 25, 5, 90))
                .withMessageContaining("neutral played percent");
        assertThatIllegalArgumentException().isThrownBy(() -> new AttachmentProfile(100, 5, 5, 25, 5, 90))
                .withMessageContaining("neutral played percent");
        assertThatIllegalArgumentException().isThrownBy(() -> new AttachmentProfile(50, 0, 5, 25, 5, 90))
                .withMessageContaining("played max points");
        assertThatIllegalArgumentException().isThrownBy(() -> new AttachmentProfile(50, 5, 0, 25, 5, 90))
                .withMessageContaining("comfortable level gap percent");
        assertThatIllegalArgumentException().isThrownBy(() -> new AttachmentProfile(50, 5, 25, 25, 5, 90))
                .withMessageContaining("outgrown level gap percent");
        assertThatIllegalArgumentException().isThrownBy(() -> new AttachmentProfile(50, 5, 5, 25, 0, 90))
                .withMessageContaining("level max points");
        assertThatIllegalArgumentException().isThrownBy(() -> new AttachmentProfile(50, 5, 5, 25, 5, 0))
                .withMessageContaining("minutes per round");
    }

    @Test
    void theDefaultsAreTheSameEveryTime() {
        assertThat(NegotiationProfile.defaults()).isEqualTo(NegotiationProfile.defaults());
    }
}
