package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class PlayerIdTest {

    @Test
    void aPositiveValueIsAnId() {
        PlayerId id = PlayerId.of(7);

        assertThat(id.value()).isEqualTo(7);
        assertThat(id).isEqualTo(new PlayerId(7));
    }

    @Test
    void zeroAndNegativeValuesAreRefusedNamingTheValue() {
        assertThatThrownBy(() -> PlayerId.of(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("player id must be positive, was 0");
        assertThatThrownBy(() -> PlayerId.of(-3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("player id must be positive, was -3");
    }

    @Test
    void idsAreOrderedByValue() {
        List<PlayerId> sorted = List.of(PlayerId.of(9), PlayerId.of(2), PlayerId.of(5)).stream()
                .sorted()
                .toList();

        assertThat(sorted).containsExactly(PlayerId.of(2), PlayerId.of(5), PlayerId.of(9));
    }
}
