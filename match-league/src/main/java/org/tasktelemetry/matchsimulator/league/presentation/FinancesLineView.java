package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record FinancesLineView(String cause, String amount, String balanceAfter) {

    public FinancesLineView {
        Objects.requireNonNull(cause, "finances line cause must not be null");
        Objects.requireNonNull(amount, "finances line amount must not be null");
        Objects.requireNonNull(balanceAfter, "finances line balance after must not be null");
    }
}
