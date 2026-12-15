package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;

public record RenewalPrices(int preferredYears, List<DemandMotive> motives, List<TermPrice> terms) {

    private static final int TERM_COUNT = PlayerContract.MAX_YEARS - PlayerContract.MIN_YEARS + 1;

    public RenewalPrices {
        Objects.requireNonNull(motives, "renewal prices motives must not be null");
        Objects.requireNonNull(terms, "renewal prices terms must not be null");
        NegotiationValueUtility.requireContractYears("preferred years", preferredYears);
        motives = List.copyOf(motives);
        terms = List.copyOf(terms);
        requireOneTermForEachYear(terms);
    }

    public TermPrice priceFor(int years) {
        NegotiationValueUtility.requireContractYears("years", years);
        int index = years - PlayerContract.MIN_YEARS;
        return terms.get(index);
    }

    private static void requireOneTermForEachYear(List<TermPrice> terms) {
        if (terms.size() != TERM_COUNT) {
            throw new IllegalArgumentException("renewal prices must have " + TERM_COUNT
                    + " terms, found " + terms.size());
        }
        for (int index = 0; index < TERM_COUNT; index++) {
            int expectedYears = PlayerContract.MIN_YEARS + index;
            TermPrice term = terms.get(index);
            requireTermOfYears(term, expectedYears);
        }
    }

    private static void requireTermOfYears(TermPrice term, int expectedYears) {
        if (term.years() != expectedYears) {
            throw new IllegalArgumentException("renewal prices terms must follow the years in order, expected "
                    + expectedYears + " years, found " + term.years());
        }
    }
}
