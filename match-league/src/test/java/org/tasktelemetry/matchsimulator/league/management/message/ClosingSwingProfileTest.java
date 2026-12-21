package org.tasktelemetry.matchsimulator.league.management.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.league.management.ApprovalBand;

class ClosingSwingProfileTest {

    private static final int MIN_TENTHS = 80;

    @Test
    void theDefaultsAreValid() {
        ClosingSwingProfile profile = ClosingSwingProfile.defaults();

        ClosingSwingProfile expected = new ClosingSwingProfile(MIN_TENTHS, ApprovalBand.LUKEWARM,
                ApprovalBand.SATISFIED);
        assertThat(profile).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -5})
    void aThresholdBelowOneTenthIsRejected(int minTenths) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ClosingSwingProfile(minTenths, ApprovalBand.LUKEWARM, ApprovalBand.SATISFIED))
                .withMessageContaining("closing swing minimum tenths");
    }

    @ParameterizedTest
    @CsvSource({
        "HOSTILE, SATISFIED, first medium band",
        "SATISFIED, SATISFIED, first high band",
        "SATISFIED, LUKEWARM, first high band"
    })
    void bandsThatDoNotGroupLowMediumAndHighInOrderAreRejected(ApprovalBand firstMediumBand,
            ApprovalBand firstHighBand, String expectedMessage) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ClosingSwingProfile(MIN_TENTHS, firstMediumBand, firstHighBand))
                .withMessageContaining(expectedMessage);
    }

    @Test
    void aMissingBandIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ClosingSwingProfile(MIN_TENTHS, null, ApprovalBand.SATISFIED))
                .withMessageContaining("first medium band");
        assertThatNullPointerException()
                .isThrownBy(() -> new ClosingSwingProfile(MIN_TENTHS, ApprovalBand.LUKEWARM, null))
                .withMessageContaining("first high band");
    }
}
