package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.Objects;

public record TalksReply(TalksOutcome outcome, int years, int amountThousands) {

    public TalksReply {
        Objects.requireNonNull(outcome, "talks reply outcome must not be null");
        NegotiationValueUtility.requireNotNegative("talks reply years", years);
        NegotiationValueUtility.requireNotNegative("talks reply amount", amountThousands);
    }
}
