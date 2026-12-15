package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class RenewalTalksTest {

    private static final RenewalPrices PRICES = NegotiationSamples.pricesOfTheSpecificationExample();

    private static RenewalTalks talksWith(NegotiationPhase phase, int gap, int patience, int startPatience,
            int breaks, int reopenAfterRounds, int lastYears) {
        return new RenewalTalks(phase, PRICES, gap, patience, startPatience, breaks, reopenAfterRounds, lastYears);
    }

    @Test
    void openTalksAreOpenAndTheOthersAreNot() {
        RenewalTalks open = NegotiationSamples.openTalks();
        RenewalTalks broken = open.broken(10);
        RenewalTalks closed = broken.closed();

        assertThat(open.isOpen()).isTrue();
        assertThat(broken.isOpen()).isFalse();
        assertThat(closed.isOpen()).isFalse();
    }

    @Test
    void theRemainingGapMustBeBetweenZeroAndAThousand() {
        assertThat(talksWith(NegotiationPhase.OPEN, 0, 3, 3, 0, 0, 2).remainingGapPermille()).isZero();
        assertThat(talksWith(NegotiationPhase.OPEN, 1000, 3, 3, 0, 0, 2).remainingGapPermille()).isEqualTo(1000);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.OPEN, -1, 3, 3, 0, 0, 2))
                .withMessageContaining("remaining gap permille");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.OPEN, 1001, 3, 3, 0, 0, 2))
                .withMessageContaining("remaining gap permille");
    }

    @Test
    void theStartPatienceIsAtLeastOne() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.OPEN, 1000, 0, 0, 0, 0, 2))
                .withMessageContaining("start patience");
    }

    @Test
    void thePatienceIsBetweenZeroAndTheStartPatience() {
        assertThat(talksWith(NegotiationPhase.OPEN, 1000, 0, 3, 0, 0, 2).patience()).isZero();
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.OPEN, 1000, -1, 3, 0, 0, 2))
                .withMessageContaining("patience must be between 0 and 3");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.OPEN, 1000, 4, 3, 0, 0, 2))
                .withMessageContaining("patience must be between 0 and 3");
    }

    @Test
    void theLastYearsMustBeAContractDuration() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.OPEN, 1000, 3, 3, 0, 0, 0))
                .withMessageContaining("last years");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.OPEN, 1000, 3, 3, 0, 0, 4))
                .withMessageContaining("last years");
    }

    @Test
    void breaksAndReopenRoundCannotBeNegative() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.OPEN, 1000, 3, 3, -1, 0, 2))
                .withMessageContaining("breaks");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.OPEN, 1000, 3, 3, 0, -1, 2))
                .withMessageContaining("reopen after rounds");
    }

    @Test
    void brokenTalksNeedABreakAndAReopenRound() {
        assertThat(talksWith(NegotiationPhase.BROKEN, 400, 0, 3, 1, 14, 2).phase())
                .isEqualTo(NegotiationPhase.BROKEN);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.BROKEN, 400, 0, 3, 0, 14, 2))
                .withMessageContaining("at least one break");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.BROKEN, 400, 0, 3, 1, 0, 2))
                .withMessageContaining("positive reopen round");
    }

    @Test
    void closedTalksNeedAtLeastOneBreak() {
        assertThat(talksWith(NegotiationPhase.CLOSED, 400, 0, 3, 3, 0, 2).phase())
                .isEqualTo(NegotiationPhase.CLOSED);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> talksWith(NegotiationPhase.CLOSED, 400, 0, 3, 0, 0, 2))
                .withMessageContaining("at least one break");
    }

    @Test
    void phaseAndPricesMustNotBeNull() {
        assertThatNullPointerException()
                .isThrownBy(() -> new RenewalTalks(null, PRICES, 1000, 3, 3, 0, 0, 2))
                .withMessageContaining("phase");
        assertThatNullPointerException()
                .isThrownBy(() -> new RenewalTalks(NegotiationPhase.OPEN, null, 1000, 3, 3, 0, 0, 2))
                .withMessageContaining("prices");
    }

    @Test
    void theWithCopiesChangeOneValueAndLeaveTheOriginalUntouched() {
        RenewalTalks original = NegotiationSamples.openTalks();

        RenewalTalks lessPatient = original.withPatience(1);
        RenewalTalks lowerGap = original.withRemainingGap(500);
        RenewalTalks otherTerm = original.withLastYears(3);

        assertThat(lessPatient.patience()).isEqualTo(1);
        assertThat(lowerGap.remainingGapPermille()).isEqualTo(500);
        assertThat(otherTerm.lastYears()).isEqualTo(3);
        assertThat(original).isEqualTo(NegotiationSamples.openTalks());
    }

    @Test
    void aWithCopyStillObeysTheGuards() {
        RenewalTalks open = NegotiationSamples.openTalks();

        assertThatIllegalArgumentException().isThrownBy(() -> open.withPatience(4));
        assertThatIllegalArgumentException().isThrownBy(() -> open.withRemainingGap(1001));
        assertThatIllegalArgumentException().isThrownBy(() -> open.withLastYears(0));
    }

    @Test
    void breakingOpenTalksCountsTheBreakEmptiesThePatienceAndSetsTheReopenRound() {
        RenewalTalks open = NegotiationSamples.openTalks().withRemainingGap(400);

        RenewalTalks broken = open.broken(14);

        assertThat(broken.phase()).isEqualTo(NegotiationPhase.BROKEN);
        assertThat(broken.breaks()).isEqualTo(1);
        assertThat(broken.patience()).isZero();
        assertThat(broken.reopenAfterRounds()).isEqualTo(14);
        assertThat(broken.remainingGapPermille()).isEqualTo(400);
        assertThat(open.phase()).isEqualTo(NegotiationPhase.OPEN);
    }

    @Test
    void onlyOpenTalksCanBreak() {
        RenewalTalks broken = NegotiationSamples.openTalks().broken(14);

        assertThatIllegalStateException().isThrownBy(() -> broken.broken(20))
                .withMessageContaining("only from OPEN");
    }

    @Test
    void reopeningBrokenTalksRestartsGapAndPatienceKeepingTheBreaks() {
        RenewalTalks broken = NegotiationSamples.openTalks().withRemainingGap(400).broken(14);

        RenewalTalks reopened = broken.reopened();

        assertThat(reopened.phase()).isEqualTo(NegotiationPhase.OPEN);
        assertThat(reopened.remainingGapPermille()).isEqualTo(RenewalTalks.FULL_GAP_PERMILLE);
        assertThat(reopened.patience()).isEqualTo(reopened.startPatience());
        assertThat(reopened.breaks()).isEqualTo(1);
        assertThat(reopened.reopenAfterRounds()).isZero();
        assertThat(broken.phase()).isEqualTo(NegotiationPhase.BROKEN);
    }

    @Test
    void onlyBrokenTalksCanBeReopened() {
        RenewalTalks open = NegotiationSamples.openTalks();

        assertThatIllegalStateException().isThrownBy(open::reopened).withMessageContaining("only from BROKEN");
    }

    @Test
    void closingTalksAfterTheLastBreakKeepsTheBreaks() {
        RenewalTalks closed = NegotiationSamples.openTalks().broken(14).closed();

        assertThat(closed.phase()).isEqualTo(NegotiationPhase.CLOSED);
        assertThat(closed.breaks()).isEqualTo(1);
    }

    @Test
    void closingOpenTalksWithoutAnyBreakIsRefused() {
        RenewalTalks open = NegotiationSamples.openTalks();

        assertThatIllegalArgumentException().isThrownBy(open::closed).withMessageContaining("at least one break");
    }
}
