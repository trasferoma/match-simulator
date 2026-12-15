package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class OfferResponseTest {

    @Test
    void aResponseCarriesItsOutcomeTheTalksAndTheAmount() {
        RenewalTalks talks = NegotiationSamples.openTalks();

        OfferResponse response = new OfferResponse(TalksOutcome.REQUEST_LOWERED, talks, 974);

        assertThat(response.outcome()).isEqualTo(TalksOutcome.REQUEST_LOWERED);
        assertThat(response.talks()).isEqualTo(talks);
        assertThat(response.amountThousands()).isEqualTo(974);
    }

    @Test
    void anAmountOfZeroIsAllowedForTheResponsesWithoutPrice() {
        RenewalTalks talks = NegotiationSamples.openTalks();

        OfferResponse response = new OfferResponse(TalksOutcome.TALKS_BROKEN, talks, 0);

        assertThat(response.amountThousands()).isZero();
    }

    @Test
    void aNegativeAmountIsRejected() {
        RenewalTalks talks = NegotiationSamples.openTalks();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OfferResponse(TalksOutcome.SIGNED, talks, -1))
                .withMessageContaining("offer response amount");
    }

    @Test
    void aMissingOutcomeOrMissingTalksAreRejected() {
        RenewalTalks talks = NegotiationSamples.openTalks();

        assertThatNullPointerException().isThrownBy(() -> new OfferResponse(null, talks, 1));
        assertThatNullPointerException().isThrownBy(() -> new OfferResponse(TalksOutcome.SIGNED, null, 1));
    }
}
