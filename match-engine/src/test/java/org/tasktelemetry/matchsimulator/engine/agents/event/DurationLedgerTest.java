package org.tasktelemetry.matchsimulator.engine.agents.event;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DurationLedgerTest {

    private final DurationLedger ledger = new DurationLedger(0.1);

    @Test
    void theTenthsLeftOverAreCarriedToTheNextEvent() {
        int first = secondsAfter(17);
        int second = secondsAfter(17);
        int third = secondsAfter(16);

        assertThat(new int[] {first, second, third}).containsExactly(1, 2, 2);
    }

    private int secondsAfter(int steps) {
        for (int step = 0; step < steps; step++) {
            ledger.tick();
        }
        return ledger.takeWholeSeconds();
    }
}
