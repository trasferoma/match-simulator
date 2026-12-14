package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class PlayerContractTest {

    @Test
    void theYearsLeftAreFromOneToThree() {
        for (int years = 1; years <= 3; years++) {
            PlayerContract contract = new PlayerContract(400, years);

            assertThat(contract.yearsLeft()).isEqualTo(years);
        }
    }

    @Test
    void zeroAndFourYearsAreRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PlayerContract(400, 0))
                .withMessageContaining("between 1 and 3")
                .withMessageContaining("found 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PlayerContract(400, 4))
                .withMessageContaining("found 4");
    }

    @Test
    void theSalaryMustBePositive() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PlayerContract(0, 2))
                .withMessageContaining("salary must be positive")
                .withMessageContaining("found 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PlayerContract(-50, 2))
                .withMessageContaining("found -50");
    }

    @Test
    void aContractIsExpiringOnlyWithOneYearLeft() {
        assertThat(new PlayerContract(400, 1).isExpiring()).isTrue();
        assertThat(new PlayerContract(400, 2).isExpiring()).isFalse();
        assertThat(new PlayerContract(400, 3).isExpiring()).isFalse();
    }

    @Test
    void aContractStartsWithoutRenewal() {
        PlayerContract contract = new PlayerContract(400, 1);

        assertThat(contract.hasRenewal()).isFalse();
        assertThat(contract.renewal()).isEmpty();
    }

    @Test
    void anExpiringContractTakesAnAgreedRenewalAndKeepsTheCurrentSalary() {
        PlayerContract contract = new PlayerContract(400, 1);
        AgreedRenewal agreed = new AgreedRenewal(520, 2);

        PlayerContract renewed = contract.withRenewal(agreed);

        assertThat(renewed.renewal()).contains(agreed);
        assertThat(renewed.hasRenewal()).isTrue();
        assertThat(renewed.salaryThousands()).isEqualTo(400);
        assertThat(renewed.yearsLeft()).isEqualTo(1);
        assertThat(renewed.isExpiring()).isTrue();
    }

    @Test
    void aRenewalIsRefusedWhenMoreThanOneYearIsLeft() {
        AgreedRenewal agreed = new AgreedRenewal(520, 2);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PlayerContract(400, 2).withRenewal(agreed))
                .withMessageContaining("only with 1 year left")
                .withMessageContaining("found 2");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PlayerContract(400, 3, agreed))
                .withMessageContaining("found 3");
    }

    @Test
    void aMissingRenewalIsRefused() {
        PlayerContract contract = new PlayerContract(400, 1);

        assertThatNullPointerException()
                .isThrownBy(() -> contract.withRenewal(null))
                .withMessageContaining("agreed renewal must not be null");
    }

    @Test
    void anAgreedRenewalHasAPositiveSalaryAndFromOneToThreeYears() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AgreedRenewal(0, 2))
                .withMessageContaining("found 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AgreedRenewal(500, 0))
                .withMessageContaining("found 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AgreedRenewal(500, 4))
                .withMessageContaining("found 4");
        assertThat(new AgreedRenewal(500, 3).years()).isEqualTo(3);
    }
}
