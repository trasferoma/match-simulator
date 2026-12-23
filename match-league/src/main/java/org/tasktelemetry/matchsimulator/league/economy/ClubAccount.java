package org.tasktelemetry.matchsimulator.league.economy;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record ClubAccount(ClubSize size, int balanceThousands, List<FinancialMovement> movements,
        ClubSizeTrack sizeTrack) {

    private static final ClubSizeTrack NO_SIZE_TRACK = ClubSizeTrack.none();

    public ClubAccount {
        Objects.requireNonNull(size, "club size must not be null");
        Objects.requireNonNull(movements, "account movements must not be null");
        Objects.requireNonNull(sizeTrack, "club size track must not be null");
        movements = List.copyOf(movements);
        requireChainedBalances(movements);
        requireLastBalanceEqualToBalance(movements, balanceThousands);
    }

    public ClubAccount(ClubSize size, int balanceThousands, List<FinancialMovement> movements) {
        this(size, balanceThousands, movements, NO_SIZE_TRACK);
    }

    public ClubAccount withSize(ClubSize newSize, ClubSizeTrack newSizeTrack) {
        return new ClubAccount(newSize, balanceThousands, movements, newSizeTrack);
    }

    public ClubAccount withMovement(FinancialMovement movement, int keptMovements) {
        Objects.requireNonNull(movement, "movement must not be null");
        requirePositiveKeptMovements(keptMovements);
        int expectedBalance = balanceThousands + movement.amountThousands();
        requireBalanceAfterEqualTo(movement, expectedBalance);
        List<FinancialMovement> extended = new ArrayList<>(movements);
        extended.add(movement);
        int extendedCount = extended.size();
        int firstKept = Math.max(0, extendedCount - keptMovements);
        List<FinancialMovement> kept = extended.subList(firstKept, extendedCount);
        return new ClubAccount(size, expectedBalance, kept, sizeTrack);
    }

    public ClubAccount withoutLog() {
        List<FinancialMovement> noMovements = List.of();
        return new ClubAccount(size, balanceThousands, noMovements, sizeTrack);
    }

    private static void requireChainedBalances(List<FinancialMovement> movements) {
        for (int index = 1; index < movements.size(); index++) {
            FinancialMovement previous = movements.get(index - 1);
            FinancialMovement current = movements.get(index);
            int expected = previous.balanceAfterThousands() + current.amountThousands();
            if (current.balanceAfterThousands() != expected) {
                throw new IllegalArgumentException("movement " + index + " must leave a balance of " + expected
                        + " (previous balance plus amount), found " + current.balanceAfterThousands());
            }
        }
    }

    private static void requireLastBalanceEqualToBalance(List<FinancialMovement> movements, int balance) {
        if (movements.isEmpty()) {
            return;
        }
        FinancialMovement last = movements.getLast();
        if (last.balanceAfterThousands() != balance) {
            throw new IllegalArgumentException("the last movement must leave the account balance " + balance
                    + ", found " + last.balanceAfterThousands());
        }
    }

    private static void requirePositiveKeptMovements(int keptMovements) {
        if (keptMovements <= 0) {
            throw new IllegalArgumentException("kept movements must be positive, found " + keptMovements);
        }
    }

    private static void requireBalanceAfterEqualTo(FinancialMovement movement, int expectedBalance) {
        if (movement.balanceAfterThousands() != expectedBalance) {
            throw new IllegalArgumentException("the movement must leave a balance of " + expectedBalance
                    + " (balance plus amount), found " + movement.balanceAfterThousands());
        }
    }
}
