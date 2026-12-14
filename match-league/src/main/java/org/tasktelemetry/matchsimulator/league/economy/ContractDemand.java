package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;
import java.util.Objects;

public record ContractDemand(int valueThousands, List<DemandMotive> motives, int minimumThousands,
        int requestThousands, int years) {

    public ContractDemand {
        Objects.requireNonNull(motives, "demand motives must not be null");
        motives = List.copyOf(motives);
        ProfileValueUtility.requirePositive("demand value", valueThousands);
        ProfileValueUtility.requirePositive("demand minimum", minimumThousands);
        ProfileValueUtility.requirePositive("demand request", requestThousands);
        requireMinimumNotAboveRequest(minimumThousands, requestThousands);
        requireYearsInRange(years);
    }

    private static void requireMinimumNotAboveRequest(int minimumThousands, int requestThousands) {
        if (minimumThousands > requestThousands) {
            throw new IllegalArgumentException("demand minimum " + minimumThousands
                    + " must not be above the request " + requestThousands);
        }
    }

    private static void requireYearsInRange(int years) {
        boolean inRange = years >= PlayerContract.MIN_YEARS && years <= PlayerContract.MAX_YEARS;
        if (!inRange) {
            throw new IllegalArgumentException("demand years must be between " + PlayerContract.MIN_YEARS
                    + " and " + PlayerContract.MAX_YEARS + ", found " + years);
        }
    }
}
