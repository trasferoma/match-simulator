package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class FinancesImpactProfileTest {

    private final FinancesImpactProfile defaults = ManagementProfile.defaults().financesImpact();

    @Test
    void theDefaultsAreFiveRoundsTenPercentOfThePayrollAndMinusThreeAndMinusEightPoints() {
        assertThat(defaults.everyRounds()).isEqualTo(5);
        assertThat(defaults.lowThresholdPercentOfPayroll()).isEqualTo(10);
        assertThat(defaults.lowTenths()).isEqualTo(-30);
        assertThat(defaults.negativeTenths()).isEqualTo(-80);
    }

    @Test
    void onlyTheMultiplesOfTheRhythmAreReviewRoundsAndNotTheRoundZero() {
        assertThat(defaults.isReviewRound(0)).isFalse();
        assertThat(defaults.isReviewRound(4)).isFalse();
        assertThat(defaults.isReviewRound(5)).isTrue();
        assertThat(defaults.isReviewRound(6)).isFalse();
        assertThat(defaults.isReviewRound(10)).isTrue();
        assertThat(defaults.isReviewRound(15)).isTrue();
    }

    @Test
    void theLowThresholdIsThePercentOfThePayrollRoundedDown() {
        assertThat(defaults.lowThresholdThousandsOf(8000)).isEqualTo(800);
        assertThat(defaults.lowThresholdThousandsOf(8009)).isEqualTo(800);
        assertThat(defaults.lowThresholdThousandsOf(0)).isZero();
    }

    @Test
    void theThresholdDoesNotOverflowOnALargePayroll() {
        FinancesImpactProfile wide = new FinancesImpactProfile(5, 100, -30, -80);

        assertThat(wide.lowThresholdThousandsOf(Integer.MAX_VALUE)).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void aRhythmOrAPercentThatIsNotPositiveIsRejected() {
        assertRejected(0, 10, -30, -80, "rounds between finances reviews must be positive");
        assertRejected(5, 0, -30, -80, "low balance threshold percent of payroll must be positive");
    }

    @Test
    void impactsThatAreNotNegativeAreRejected() {
        assertRejected(5, 10, 0, -80, "low finances impact must be negative");
        assertRejected(5, 10, -30, 0, "negative finances impact must be negative");
    }

    @Test
    void aNegativeBalanceMilderThanALowOneIsRejected() {
        assertRejected(5, 10, -80, -30, "must not be milder than the low one");
    }

    @Test
    void equalImpactsAreAccepted() {
        FinancesImpactProfile equal = new FinancesImpactProfile(5, 10, -50, -50);

        assertThat(equal.negativeTenths()).isEqualTo(equal.lowTenths());
    }

    private static void assertRejected(int everyRounds, int percent, int lowTenths, int negativeTenths,
            String message) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new FinancesImpactProfile(everyRounds, percent, lowTenths, negativeTenths))
                .withMessageContaining(message);
    }
}
