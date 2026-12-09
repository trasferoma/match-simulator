package org.tasktelemetry.matchsimulator.narration.quick;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class QuickStopConfigTest {

    @Test
    void byDefaultTheOpponentStopsTheMatchOnlyWithGoalsAndDismissals() {
        QuickStopConfig defaults = QuickStopConfig.defaults();

        assertThat(defaults.stopsAlsoForTheOpponent(QuickStopReason.GOAL)).isTrue();
        assertThat(defaults.stopsAlsoForTheOpponent(QuickStopReason.SENT_OFF)).isTrue();
        assertThat(defaults.stopsAlsoForTheOpponent(QuickStopReason.INJURY)).isFalse();
        assertThat(defaults.stopsAlsoForTheOpponent(QuickStopReason.HALF_TIME)).isFalse();
    }

    @Test
    void theReasonsAreCopiedAndCannotBeChangedAfterwards() {
        Set<QuickStopReason> reasons = EnumSet.of(QuickStopReason.INJURY);
        QuickStopConfig config = new QuickStopConfig(reasons);

        reasons.add(QuickStopReason.GOAL);

        assertThat(config.stopsAlsoForTheOpponent(QuickStopReason.GOAL)).isFalse();
        assertThatThrownBy(() -> config.reasonsAlsoForTheOpponent().add(QuickStopReason.GOAL))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void noReasonsAtAllIsAValidConfiguration() {
        QuickStopConfig config = new QuickStopConfig(Set.of());

        assertThat(config.stopsAlsoForTheOpponent(QuickStopReason.GOAL)).isFalse();
    }

    @Test
    void theReasonsMustNotBeNull() {
        assertThatThrownBy(() -> new QuickStopConfig(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("reasons also for the opponent");
    }
}
