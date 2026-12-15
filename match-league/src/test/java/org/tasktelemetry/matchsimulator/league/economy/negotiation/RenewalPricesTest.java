package org.tasktelemetry.matchsimulator.league.economy.negotiation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;

class RenewalPricesTest {

    @Test
    void thePriceOfEachDurationIsFoundByItsYears() {
        RenewalPrices prices = NegotiationSamples.pricesOfTheSpecificationExample();

        assertThat(prices.priceFor(1)).isEqualTo(new TermPrice(1, 1020, 1104));
        assertThat(prices.priceFor(2)).isEqualTo(new TermPrice(2, 940, 1008));
        assertThat(prices.priceFor(3)).isEqualTo(new TermPrice(3, 1020, 1104));
    }

    @Test
    void theTermsKeepTheOrderOfTheYears() {
        RenewalPrices prices = NegotiationSamples.pricesOfTheSpecificationExample();

        assertThat(prices.terms()).extracting(TermPrice::years).containsExactly(1, 2, 3);
    }

    @Test
    void aDurationOutsideTheContractRangeHasNoPrice() {
        RenewalPrices prices = NegotiationSamples.pricesOfTheSpecificationExample();

        assertThatIllegalArgumentException().isThrownBy(() -> prices.priceFor(0))
                .withMessageContaining("between 1 and 3");
        assertThatIllegalArgumentException().isThrownBy(() -> prices.priceFor(4))
                .withMessageContaining("between 1 and 3");
    }

    @Test
    void thePreferredYearsMustBeAContractDuration() {
        List<DemandMotive> noMotives = List.of();
        List<TermPrice> terms = NegotiationSamples.termsOfTheSpecificationExample();

        assertThatIllegalArgumentException().isThrownBy(() -> new RenewalPrices(0, noMotives, terms))
                .withMessageContaining("preferred years");
        assertThatIllegalArgumentException().isThrownBy(() -> new RenewalPrices(4, noMotives, terms))
                .withMessageContaining("preferred years");
    }

    @Test
    void thereMustBeExactlyThreeTerms() {
        List<DemandMotive> noMotives = List.of();
        List<TermPrice> twoTerms = List.of(new TermPrice(1, 1020, 1104), new TermPrice(2, 940, 1008));
        List<TermPrice> fourTerms = new ArrayList<>(NegotiationSamples.termsOfTheSpecificationExample());
        fourTerms.add(new TermPrice(3, 1020, 1104));

        assertThatIllegalArgumentException().isThrownBy(() -> new RenewalPrices(2, noMotives, twoTerms))
                .withMessageContaining("3 terms, found 2");
        assertThatIllegalArgumentException().isThrownBy(() -> new RenewalPrices(2, noMotives, fourTerms))
                .withMessageContaining("3 terms, found 4");
    }

    @Test
    void theTermsMustFollowTheYearsInOrder() {
        List<DemandMotive> noMotives = List.of();
        List<TermPrice> shuffled = List.of(new TermPrice(2, 940, 1008), new TermPrice(1, 1020, 1104),
                new TermPrice(3, 1020, 1104));

        assertThatIllegalArgumentException().isThrownBy(() -> new RenewalPrices(2, noMotives, shuffled))
                .withMessageContaining("in order");
    }

    @Test
    void theListsAreCopiedAndCannotBeChangedFromOutside() {
        DemandMotive motive = new DemandMotive(DemandReason.REGULAR_STARTER, -5);
        List<DemandMotive> motives = new ArrayList<>(List.of(motive));
        List<TermPrice> terms = new ArrayList<>(NegotiationSamples.termsOfTheSpecificationExample());
        RenewalPrices prices = new RenewalPrices(2, motives, terms);

        motives.clear();
        terms.clear();

        assertThat(prices.motives()).containsExactly(motive);
        assertThat(prices.terms()).hasSize(3);
        assertThatThrownBy(() -> prices.motives().add(motive)).isInstanceOf(UnsupportedOperationException.class);
        TermPrice extraTerm = new TermPrice(1, 1, 1);
        assertThatThrownBy(() -> prices.terms().add(extraTerm)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void nullListsAreRefused() {
        List<TermPrice> terms = NegotiationSamples.termsOfTheSpecificationExample();
        List<DemandMotive> noMotives = List.of();

        assertThatNullPointerException().isThrownBy(() -> new RenewalPrices(2, null, terms))
                .withMessageContaining("motives");
        assertThatNullPointerException().isThrownBy(() -> new RenewalPrices(2, noMotives, null))
                .withMessageContaining("terms");
    }

    @Test
    void aTermPriceNeedsAContractDurationAPositiveMinimumAndAnOpeningNotBelowIt() {
        assertThatIllegalArgumentException().isThrownBy(() -> new TermPrice(0, 100, 110))
                .withMessageContaining("years");
        assertThatIllegalArgumentException().isThrownBy(() -> new TermPrice(4, 100, 110))
                .withMessageContaining("years");
        assertThatIllegalArgumentException().isThrownBy(() -> new TermPrice(1, 0, 110))
                .withMessageContaining("minimum must be positive");
        assertThatIllegalArgumentException().isThrownBy(() -> new TermPrice(1, 100, 99))
                .withMessageContaining("below the minimum 100");
    }

    @Test
    void aTermPriceMayOpenAtItsMinimum() {
        TermPrice satisfied = new TermPrice(2, 600, 600);

        assertThat(satisfied.openingRequestThousands()).isEqualTo(satisfied.minimumThousands());
    }
}
