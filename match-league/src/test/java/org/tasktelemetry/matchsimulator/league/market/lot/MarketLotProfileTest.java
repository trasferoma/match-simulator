package org.tasktelemetry.matchsimulator.league.market.lot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MarketLotProfileTest {

    @ParameterizedTest
    @CsvSource({"0, 5, 'rounds between lots must be positive, found 0'",
            "-1, 5, 'rounds between lots must be positive, found -1'",
            "6, -1, 'players per series must not be negative, found -1'"})
    void anIntervalBelowOneOrANegativeLotIsRefused(int rounds, int players, String message) {
        assertThatIllegalArgumentException().isThrownBy(() -> new MarketLotProfile(rounds, players))
                .withMessageContaining(message);
    }

    @Test
    void aLotOfZeroPlayersMeansNoLotAndIsAccepted() {
        MarketLotProfile noLot = new MarketLotProfile(6, 0);

        assertThat(noLot.playersPerSeries()).isZero();
    }
}
