package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;
import java.util.Objects;

public record FinancialMovement(MovementCause cause, int amountThousands, int balanceAfterThousands,
        int closedRounds, List<String> arguments) {

    public FinancialMovement {
        Objects.requireNonNull(cause, "movement cause must not be null");
        Objects.requireNonNull(arguments, "movement arguments must not be null");
        arguments = List.copyOf(arguments);
        requireNotNegativeClosedRounds(closedRounds);
    }

    private static void requireNotNegativeClosedRounds(int closedRounds) {
        if (closedRounds < 0) {
            throw new IllegalArgumentException("movement closed rounds must not be negative, found "
                    + closedRounds);
        }
    }
}
