package org.tasktelemetry.matchsimulator.league.economy;

public record AgreedRenewal(int salaryThousands, int years) {

    public AgreedRenewal {
        requirePositiveSalary(salaryThousands);
        requireYearsInRange(years);
    }

    private static void requirePositiveSalary(int salaryThousands) {
        if (salaryThousands <= 0) {
            throw new IllegalArgumentException("renewal salary must be positive, found " + salaryThousands);
        }
    }

    private static void requireYearsInRange(int years) {
        boolean inRange = years >= PlayerContract.MIN_YEARS && years <= PlayerContract.MAX_YEARS;
        if (!inRange) {
            throw new IllegalArgumentException("renewal years must be between " + PlayerContract.MIN_YEARS
                    + " and " + PlayerContract.MAX_YEARS + ", found " + years);
        }
    }
}
