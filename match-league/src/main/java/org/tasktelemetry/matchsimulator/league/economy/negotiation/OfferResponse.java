package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Objects;

public record OfferResponse(TalksOutcome outcome, RenewalTalks talks, int amountThousands) {

    public OfferResponse {
        Objects.requireNonNull(outcome, "offer response outcome must not be null");
        Objects.requireNonNull(talks, "offer response talks must not be null");
        NegotiationValueUtility.requireNotNegative("offer response amount", amountThousands);
    }
}
