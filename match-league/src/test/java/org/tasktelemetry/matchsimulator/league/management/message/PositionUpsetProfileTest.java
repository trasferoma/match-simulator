package org.tasktelemetry.matchsimulator.league.management.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PositionUpsetProfileTest {

    private static final int GAP = 10;
    private static final int ROUNDS = 5;

    @Test
    void theDefaultsAreValid() {
        PositionUpsetProfile profile = PositionUpsetProfile.defaults();

        assertThat(profile).isEqualTo(new PositionUpsetProfile(GAP, ROUNDS));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -3})
    void aGapBelowOneIsRejected(int gap) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PositionUpsetProfile(gap, ROUNDS))
                .withMessageContaining("position upset minimum gap");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -3})
    void roundsBelowOneAreRejected(int rounds) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PositionUpsetProfile(GAP, rounds))
                .withMessageContaining("position upset minimum rounds");
    }
}
