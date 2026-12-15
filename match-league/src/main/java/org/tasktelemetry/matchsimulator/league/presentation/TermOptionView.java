package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;

public record TermOptionView(int years, String label, boolean selected) {

    public TermOptionView {
        Objects.requireNonNull(label, "term option label must not be null");
        requireContractYears(years);
    }

    private static void requireContractYears(int years) {
        boolean inRange = years >= PlayerContract.MIN_YEARS && years <= PlayerContract.MAX_YEARS;
        if (!inRange) {
            throw new IllegalArgumentException("term option years must be between " + PlayerContract.MIN_YEARS
                    + " and " + PlayerContract.MAX_YEARS + ", found " + years);
        }
    }
}
