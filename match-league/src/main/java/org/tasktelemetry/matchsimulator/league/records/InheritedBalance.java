package org.tasktelemetry.matchsimulator.league.records;

import java.util.Objects;
import java.util.OptionalInt;

public record InheritedBalance(OptionalInt balanceThousands) {

    private static final OptionalInt NO_BALANCE = OptionalInt.empty();
    private static final InheritedBalance NONE = new InheritedBalance(NO_BALANCE);

    public InheritedBalance {
        Objects.requireNonNull(balanceThousands, "inherited balance must not be null");
    }

    public static InheritedBalance none() {
        return NONE;
    }

    public static InheritedBalance of(int balanceThousands) {
        OptionalInt inherited = OptionalInt.of(balanceThousands);
        return new InheritedBalance(inherited);
    }

    public boolean allowsHighest(int balance) {
        return balanceThousands.isEmpty() || balance > balanceThousands.getAsInt();
    }

    public boolean allowsLowest(int balance) {
        return balanceThousands.isEmpty() || balance < balanceThousands.getAsInt();
    }
}
