package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

public record OfferOptionView(String label, int amountThousands) {

    public OfferOptionView {
        Objects.requireNonNull(label, "offer option label must not be null");
        requirePositiveAmount(amountThousands);
    }

    private static void requirePositiveAmount(int amountThousands) {
        if (amountThousands <= 0) {
            throw new IllegalArgumentException("offer option amount must be positive, found " + amountThousands);
        }
    }
}
