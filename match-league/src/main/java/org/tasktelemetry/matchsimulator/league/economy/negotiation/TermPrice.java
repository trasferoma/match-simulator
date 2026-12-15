package org.tasktelemetry.matchsimulator.league.economy.negotiation;

public record TermPrice(int years, int minimumThousands, int openingRequestThousands) {

    public TermPrice {
        NegotiationValueUtility.requireContractYears("term price years", years);
        NegotiationValueUtility.requirePositive("term price minimum", minimumThousands);
        requireOpeningNotBelowMinimum(minimumThousands, openingRequestThousands);
    }

    private static void requireOpeningNotBelowMinimum(int minimumThousands, int openingRequestThousands) {
        if (openingRequestThousands < minimumThousands) {
            throw new IllegalArgumentException("term price opening request must not be below the minimum "
                    + minimumThousands + ", found " + openingRequestThousands);
        }
    }
}
