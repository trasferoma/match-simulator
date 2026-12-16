package org.tasktelemetry.matchsimulator.league.market;

import java.util.Objects;
import java.util.Optional;

public record PurchaseQuote(int priceThousands, int salaryThousands, int years, int remainingSalaryThousands,
        int totalThousands, Optional<PurchaseOutcome> refusal) {

    public PurchaseQuote {
        Objects.requireNonNull(refusal, "quote refusal must not be null");
        requireNotNegative("quote price", priceThousands);
        requireNotNegative("quote salary", salaryThousands);
        requireNotNegative("quote years", years);
        requireNotNegative("quote remaining salary", remainingSalaryThousands);
        requireTotalOfPriceAndRemainingSalary(priceThousands, remainingSalaryThousands, totalThousands);
        requireRefusalIsNotPurchase(refusal);
    }

    private static void requireNotNegative(String name, int value) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative, found " + value);
        }
    }

    private static void requireTotalOfPriceAndRemainingSalary(int priceThousands, int remainingSalaryThousands,
            int totalThousands) {
        int expectedTotal = priceThousands + remainingSalaryThousands;
        if (totalThousands != expectedTotal) {
            throw new IllegalArgumentException("quote total must be price plus remaining salary, expected "
                    + expectedTotal + ", found " + totalThousands);
        }
    }

    private static void requireRefusalIsNotPurchase(Optional<PurchaseOutcome> refusal) {
        boolean purchaseAsRefusal = refusal.filter(outcome -> outcome == PurchaseOutcome.BOUGHT).isPresent();
        if (purchaseAsRefusal) {
            throw new IllegalArgumentException("quote refusal must not be " + PurchaseOutcome.BOUGHT);
        }
    }
}
