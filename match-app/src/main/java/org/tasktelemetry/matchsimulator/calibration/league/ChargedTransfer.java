package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.market.Transfer;

public record ChargedTransfer(Transfer transfer, int remainingSalaryThousands) {

    public ChargedTransfer {
        Objects.requireNonNull(transfer, "transfer must not be null");
        if (remainingSalaryThousands < 0) {
            throw new IllegalArgumentException(
                    "remaining salary must not be negative, found " + remainingSalaryThousands);
        }
    }

    public int priceThousands() {
        return transfer.priceThousands();
    }

    public int buyerCostThousands() {
        return transfer.priceThousands() + remainingSalaryThousands;
    }
}
