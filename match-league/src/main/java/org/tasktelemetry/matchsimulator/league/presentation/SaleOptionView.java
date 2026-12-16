package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record SaleOptionView(int percent, String label) {

    public SaleOptionView {
        Objects.requireNonNull(label, "sale option label must not be null");
    }
}
