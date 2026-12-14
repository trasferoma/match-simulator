package org.tasktelemetry.matchsimulator.league.economy;

import java.util.Objects;
import java.util.Optional;

public record PlayerContract(int salaryThousands, int yearsLeft, AgreedRenewal renewalOrNull) {

    public static final int MIN_YEARS = 1;
    public static final int MAX_YEARS = 3;
    public static final int EXPIRING_YEARS = 1;

    public PlayerContract {
        requirePositiveSalary(salaryThousands);
        requireYearsInRange(yearsLeft);
        requireRenewalOnlyWhenExpiring(yearsLeft, renewalOrNull);
    }

    public PlayerContract(int salaryThousands, int yearsLeft) {
        this(salaryThousands, yearsLeft, null);
    }

    public boolean isExpiring() {
        return yearsLeft == EXPIRING_YEARS;
    }

    public Optional<AgreedRenewal> renewal() {
        return Optional.ofNullable(renewalOrNull);
    }

    public boolean hasRenewal() {
        return renewalOrNull != null;
    }

    public PlayerContract withRenewal(AgreedRenewal renewal) {
        Objects.requireNonNull(renewal, "agreed renewal must not be null");
        return new PlayerContract(salaryThousands, yearsLeft, renewal);
    }

    private static void requirePositiveSalary(int salaryThousands) {
        if (salaryThousands <= 0) {
            throw new IllegalArgumentException("contract salary must be positive, found " + salaryThousands);
        }
    }

    private static void requireYearsInRange(int yearsLeft) {
        boolean inRange = yearsLeft >= MIN_YEARS && yearsLeft <= MAX_YEARS;
        if (!inRange) {
            throw new IllegalArgumentException("contract years left must be between " + MIN_YEARS + " and "
                    + MAX_YEARS + ", found " + yearsLeft);
        }
    }

    private static void requireRenewalOnlyWhenExpiring(int yearsLeft, AgreedRenewal renewalOrNull) {
        boolean renewedWhileNotExpiring = renewalOrNull != null && yearsLeft != EXPIRING_YEARS;
        if (renewedWhileNotExpiring) {
            throw new IllegalArgumentException("a renewal can be agreed only with " + EXPIRING_YEARS
                    + " year left, found " + yearsLeft);
        }
    }
}
