package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class FinancesViewsTest {

    private static FinancesView viewWith(List<FinancesLineView> lines) {
        return new FinancesView("Conti", "Saldo: 1,2 mln", "Conti in attivo", "Monte stipendi: 900 mila l'anno",
                "Nessun contratto in scadenza", "Ultimi movimenti", lines, "Dirigenza: nessuna variazione");
    }

    @Test
    void theMovementLinesAreCopiedAndCannotBeChanged() {
        List<FinancesLineView> lines = new ArrayList<>();
        lines.add(new FinancesLineView("Budget iniziale", "+1,2 mln", "1,2 mln"));

        FinancesView view = viewWith(lines);
        lines.clear();

        assertThat(view.movementLines()).hasSize(1);
        assertThatThrownBy(() -> view.movementLines().add(new FinancesLineView("a", "b", "c")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theFinancesViewRefusesNullTexts() {
        assertThatNullPointerException()
                .isThrownBy(() -> new FinancesView(null, "", "", "", "", "", List.of(), ""))
                .withMessageContaining("finances title must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new FinancesLineView("causa", null, "saldo"))
                .withMessageContaining("amount must not be null");
    }

    @Test
    void theContractViewCopiesItsMotivesAndRefusesNullTexts() {
        List<String> motives = new ArrayList<>();
        motives.add("Giovane promessa +8%");

        ContractView view = new ContractView("420 mila l'anno, ancora 1 anno", "In scadenza", "Chiede 450 mila",
                "Preferisce 2 anni", motives, true, "Firma il rinnovo");
        motives.clear();

        assertThat(view.motiveLines()).containsExactly("Giovane promessa +8%");
        assertThatThrownBy(() -> view.motiveLines().add("altro")).isInstanceOf(UnsupportedOperationException.class);
        assertThatNullPointerException()
                .isThrownBy(() -> new ContractView(null, "", "", "", List.of(), false, ""))
                .withMessageContaining("contract line must not be null");
    }

    @Test
    void theEmptyContractViewHasNoTextsNoMotivesAndNoRenewalOffer() {
        ContractView none = ContractView.none();

        assertThat(none.contractLine()).isEmpty();
        assertThat(none.expiryLine()).isEmpty();
        assertThat(none.demandLine()).isEmpty();
        assertThat(none.yearsLine()).isEmpty();
        assertThat(none.motiveLines()).isEmpty();
        assertThat(none.renewalOffered()).isFalse();
        assertThat(none.renewalLabel()).isEmpty();
    }
}
