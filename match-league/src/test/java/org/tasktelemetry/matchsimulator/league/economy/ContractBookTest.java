package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

class ContractBookTest {

    private static final PlayerKey REDS_ROSSI = new PlayerKey("Reds", "Rossi");
    private static final PlayerKey REDS_VERDI = new PlayerKey("Reds", "Verdi");
    private static final PlayerKey REDS_BIANCHI = new PlayerKey("Reds", "Bianchi");
    private static final PlayerKey BLUES_NERI = new PlayerKey("Blues", "Neri");

    private static ContractBook bookWithFourPlayers() {
        Map<PlayerKey, PlayerContract> entries = new LinkedHashMap<>();
        entries.put(REDS_ROSSI, new PlayerContract(400, 1));
        entries.put(REDS_VERDI, new PlayerContract(300, 2));
        entries.put(REDS_BIANCHI, new PlayerContract(200, 1));
        entries.put(BLUES_NERI, new PlayerContract(100, 1));
        return ContractBook.of(entries);
    }

    @Test
    void theEntriesAreOrderedByPlayerKeyWhateverTheInsertionOrder() {
        ContractBook book = bookWithFourPlayers();

        assertThat(book.entries().keySet()).containsExactly(BLUES_NERI, REDS_BIANCHI, REDS_ROSSI, REDS_VERDI);
    }

    @Test
    void theEntriesCannotBeChangedFromOutside() {
        ContractBook book = bookWithFourPlayers();

        assertThatThrownBy(() -> book.entries().put(REDS_ROSSI, new PlayerContract(1, 1)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void aNullKeyOrContractIsRefused() {
        Map<PlayerKey, PlayerContract> withNullContract = new LinkedHashMap<>();
        withNullContract.put(REDS_ROSSI, null);

        assertThatNullPointerException()
                .isThrownBy(() -> ContractBook.of(withNullContract))
                .withMessageContaining("null value");
        assertThatNullPointerException()
                .isThrownBy(() -> ContractBook.EMPTY.with(null, new PlayerContract(1, 1)))
                .withMessageContaining("player key must not be null");
    }

    @Test
    void theContractOfAMissingPlayerIsEmpty() {
        assertThat(ContractBook.EMPTY.contractOf(REDS_ROSSI)).isEmpty();
    }

    @Test
    void withAddsOrReplacesAContractAndLeavesTheOriginalUntouched() {
        ContractBook book = bookWithFourPlayers();
        PlayerContract replacement = new PlayerContract(999, 3);

        ContractBook updated = book.with(REDS_ROSSI, replacement);

        assertThat(updated.contractOf(REDS_ROSSI)).contains(replacement);
        assertThat(book.contractOf(REDS_ROSSI).orElseThrow().salaryThousands()).isEqualTo(400);
    }

    @Test
    void withoutRemovesAContractAndLeavesTheOriginalUntouched() {
        ContractBook book = bookWithFourPlayers();

        ContractBook updated = book.without(REDS_ROSSI);

        assertThat(updated.contractOf(REDS_ROSSI)).isEmpty();
        assertThat(updated.entries()).hasSize(3);
        assertThat(book.entries()).hasSize(4);
    }

    @Test
    void withRenewalAgreesTheRenewalOfAnExpiringContract() {
        ContractBook book = bookWithFourPlayers();
        AgreedRenewal agreed = new AgreedRenewal(450, 2);

        ContractBook updated = book.withRenewal(REDS_ROSSI, agreed);

        PlayerContract renewed = updated.contractOf(REDS_ROSSI).orElseThrow();
        assertThat(renewed.renewal()).contains(agreed);
        assertThat(renewed.salaryThousands()).isEqualTo(400);
        assertThat(book.contractOf(REDS_ROSSI).orElseThrow().hasRenewal()).isFalse();
    }

    @Test
    void withRenewalRefusesAContractThatIsNotExpiring() {
        ContractBook book = bookWithFourPlayers();
        AgreedRenewal agreed = new AgreedRenewal(450, 2);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> book.withRenewal(REDS_VERDI, agreed))
                .withMessageContaining("only with 1 year left");
    }

    @Test
    void withRenewalRefusesAMissingContract() {
        ContractBook book = bookWithFourPlayers();
        PlayerKey stranger = new PlayerKey("Reds", "Gialli");
        AgreedRenewal agreed = new AgreedRenewal(450, 2);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> book.withRenewal(stranger, agreed))
                .withMessageContaining("no contract to renew");
    }

    @Test
    void thePayrollOfATeamSumsTheCurrentSalariesAndNotTheRenewals() {
        ContractBook book = bookWithFourPlayers().withRenewal(REDS_ROSSI, new AgreedRenewal(900, 3));

        assertThat(book.payrollOf("Reds")).isEqualTo(900);
        assertThat(book.payrollOf("Blues")).isEqualTo(100);
        assertThat(book.payrollOf("Greens")).isZero();
    }

    @Test
    void theExpiringContractsWithoutRenewalOfATeamAreListedInOrder() {
        ContractBook book = bookWithFourPlayers().withRenewal(REDS_ROSSI, new AgreedRenewal(900, 3));

        List<PlayerKey> expiring = book.expiringWithoutRenewal("Reds");

        assertThat(expiring).containsExactly(REDS_BIANCHI);
        assertThat(book.expiringWithoutRenewal("Blues")).containsExactly(BLUES_NERI);
        assertThat(book.expiringWithoutRenewal("Greens")).isEmpty();
    }

    @Test
    void twoBooksWithTheSameContractsAreEqual() {
        assertThat(bookWithFourPlayers()).isEqualTo(bookWithFourPlayers());
        assertThat(bookWithFourPlayers()).hasSameHashCodeAs(bookWithFourPlayers());
        assertThat(bookWithFourPlayers()).isNotEqualTo(ContractBook.EMPTY);
    }
}
