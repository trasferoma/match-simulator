package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import java.util.List;

import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;

final class NegotiationSamples {

    private NegotiationSamples() {
    }

    static List<TermPrice> termsOfTheSpecificationExample() {
        TermPrice oneYear = new TermPrice(1, 1020, 1104);
        TermPrice twoYears = new TermPrice(2, 940, 1008);
        TermPrice threeYears = new TermPrice(3, 1020, 1104);
        return List.of(oneYear, twoYears, threeYears);
    }

    static RenewalPrices pricesOfTheSpecificationExample() {
        List<DemandMotive> noMotives = List.of();
        List<TermPrice> terms = termsOfTheSpecificationExample();
        return new RenewalPrices(2, noMotives, terms);
    }

    static RenewalPrices pricesWithOneMotive() {
        DemandMotive motive = new DemandMotive(DemandReason.REGULAR_STARTER, -5);
        List<TermPrice> terms = termsOfTheSpecificationExample();
        return new RenewalPrices(2, List.of(motive), terms);
    }

    static RenewalTalks openTalks() {
        RenewalPrices prices = pricesOfTheSpecificationExample();
        return new RenewalTalks(NegotiationPhase.OPEN, prices, RenewalTalks.FULL_GAP_PERMILLE, 3, 3, 0, 0, 2);
    }
}
