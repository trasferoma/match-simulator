package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class TalksReplyTest {

    @Test
    void aReplyCarriesItsOutcomeTheYearsAndTheAmount() {
        TalksReply reply = new TalksReply(TalksOutcome.SIGNED, 2, 957);

        assertThat(reply.outcome()).isEqualTo(TalksOutcome.SIGNED);
        assertThat(reply.years()).isEqualTo(2);
        assertThat(reply.amountThousands()).isEqualTo(957);
    }

    @Test
    void zeroYearsAndZeroAmountAreAllowedForTheRefusals() {
        TalksReply reply = new TalksReply(TalksOutcome.NOT_EXPIRING, 0, 0);

        assertThat(reply.years()).isZero();
        assertThat(reply.amountThousands()).isZero();
    }

    @Test
    void negativeYearsOrAmountAreRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TalksReply(TalksOutcome.SIGNED, -1, 0))
                .withMessageContaining("talks reply years");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TalksReply(TalksOutcome.SIGNED, 1, -1))
                .withMessageContaining("talks reply amount");
    }

    @Test
    void aMissingOutcomeIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new TalksReply(null, 1, 1));
    }
}
