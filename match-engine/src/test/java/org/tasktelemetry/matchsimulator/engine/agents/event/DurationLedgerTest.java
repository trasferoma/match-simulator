package org.tasktelemetry.matchsimulator.engine.agents.event;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DurationLedgerTest {

    private final DurationLedger ledger = new DurationLedger(0.1, 4);

    @Test
    void theClockRunsAtItsPaceAndTheTenthsLeftOverAreCarriedToTheNextEvent() {
        int first = secondsAfter(17);
        int second = secondsAfter(17);
        int third = secondsAfter(16);

        assertThat(new int[] {first, second, third}).containsExactly(6, 7, 7);
    }

    @Test
    void theTimeWithoutEventsCanBeReadAsTimePlayedOnThePitch() {
        tick(100);

        assertThat(ledger.pendingPlayedSeconds()).isEqualTo(10);
        assertThat(ledger.pendingSeconds()).isEqualTo(40);
    }

    private int secondsAfter(int steps) {
        tick(steps);
        return ledger.takeWholeSeconds();
    }

    private void tick(int steps) {
        for (int step = 0; step < steps; step++) {
            ledger.tick();
        }
    }
}
