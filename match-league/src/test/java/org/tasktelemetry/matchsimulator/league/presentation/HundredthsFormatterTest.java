package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class HundredthsFormatterTest {

    private final HundredthsFormatter formatter = new HundredthsFormatter();

    @Test
    void theWholePartAndTheTwoDecimalDigitsAreSeparatedByTheComma() {
        assertThat(formatter.format(72)).isEqualTo("0,72");
        assertThat(formatter.format(109)).isEqualTo("1,09");
        assertThat(formatter.format(1234)).isEqualTo("12,34");
    }

    @Test
    void theDecimalDigitsKeepTheirLeadingAndTrailingZeros() {
        assertThat(formatter.format(0)).isEqualTo("0,00");
        assertThat(formatter.format(5)).isEqualTo("0,05");
        assertThat(formatter.format(100)).isEqualTo("1,00");
        assertThat(formatter.format(110)).isEqualTo("1,10");
    }

    @Test
    void aNegativeNumberIsRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> formatter.format(-1));
    }
}
