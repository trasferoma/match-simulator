package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class NegotiationViewsTest {

    private static NegotiationView viewWith(List<TermOptionView> terms, List<OfferOptionView> offers,
            List<String> motives) {
        return new NegotiationView("Disponibile", "Chiede 1008 mila", 2, terms, offers, motives, "", true, false,
                "");
    }

    @Test
    void noneIsAnEmptySectionWithNothingEnabled() {
        NegotiationView none = NegotiationView.none();

        assertThat(none.moodLine()).isEmpty();
        assertThat(none.requestLine()).isEmpty();
        assertThat(none.selectedYears()).isZero();
        assertThat(none.termOptions()).isEmpty();
        assertThat(none.offerOptions()).isEmpty();
        assertThat(none.motiveLines()).isEmpty();
        assertThat(none.reopenLine()).isEmpty();
        assertThat(none.offerEnabled()).isFalse();
        assertThat(none.reopenEnabled()).isFalse();
        assertThat(none.reopenLabel()).isEmpty();
    }

    @Test
    void theListsAreCopiedAndCannotBeChangedFromOutside() {
        List<TermOptionView> terms = new ArrayList<>(List.of(new TermOptionView(2, "2 anni: 1008 mila", true)));
        List<OfferOptionView> offers = new ArrayList<>(List.of(new OfferOptionView("Accetta: 1008 mila", 1008)));
        List<String> motives = new ArrayList<>(List.of("Ha giocato quasi sempre -5%"));
        NegotiationView view = viewWith(terms, offers, motives);

        terms.clear();
        offers.clear();
        motives.clear();

        assertThat(view.termOptions()).hasSize(1);
        assertThat(view.offerOptions()).hasSize(1);
        assertThat(view.motiveLines()).containsExactly("Ha giocato quasi sempre -5%");
        assertThatThrownBy(() -> view.termOptions().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> view.offerOptions().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> view.motiveLines().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void textsAndListsMustNotBeNull() {
        List<TermOptionView> noTerms = List.of();
        List<OfferOptionView> noOffers = List.of();
        List<String> noMotives = List.of();

        assertThatNullPointerException()
                .isThrownBy(() -> new NegotiationView(null, "", 0, noTerms, noOffers, noMotives, "", false, false, ""))
                .withMessageContaining("mood line");
        assertThatNullPointerException()
                .isThrownBy(() -> new NegotiationView("", "", 0, null, noOffers, noMotives, "", false, false, ""))
                .withMessageContaining("term options");
        assertThatNullPointerException()
                .isThrownBy(() -> new NegotiationView("", "", 0, noTerms, noOffers, noMotives, "", false, false,
                        null))
                .withMessageContaining("reopen label");
    }

    @Test
    void theSelectedYearsCannotBeNegative() {
        List<TermOptionView> noTerms = List.of();
        List<OfferOptionView> noOffers = List.of();
        List<String> noMotives = List.of();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NegotiationView("", "", -1, noTerms, noOffers, noMotives, "", false, false, ""))
                .withMessageContaining("selected years");
    }

    @Test
    void aTermOptionNeedsALabelAndAContractDuration() {
        assertThatNullPointerException().isThrownBy(() -> new TermOptionView(1, null, false))
                .withMessageContaining("label");
        assertThatIllegalArgumentException().isThrownBy(() -> new TermOptionView(0, "0 anni", false))
                .withMessageContaining("between 1 and 3");
        assertThatIllegalArgumentException().isThrownBy(() -> new TermOptionView(4, "4 anni", false))
                .withMessageContaining("between 1 and 3");
    }

    @Test
    void anOfferOptionNeedsALabelAndAPositiveAmount() {
        assertThatNullPointerException().isThrownBy(() -> new OfferOptionView(null, 100))
                .withMessageContaining("label");
        assertThatIllegalArgumentException().isThrownBy(() -> new OfferOptionView("Offri", 0))
                .withMessageContaining("positive");
    }
}
