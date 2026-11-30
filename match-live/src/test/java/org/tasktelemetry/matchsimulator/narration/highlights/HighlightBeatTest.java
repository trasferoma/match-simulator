package org.tasktelemetry.matchsimulator.narration.highlights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.narration.field.PitchPoint;
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;

class HighlightBeatTest {

    private static final PitchScene EMPTY_SCENE = new PitchScene(List.of(), new PitchPoint(0.5, 0.5),
            Optional.empty());

    @Test
    void aFieldMoveWithZeroDurationIsAllowed() {
        HighlightBeat.FieldMove move = new HighlightBeat.FieldMove(EMPTY_SCENE, Duration.ZERO);

        assertThat(move.duration()).isEqualTo(Duration.ZERO);
    }

    @Test
    void aFieldMoveWithNegativeDurationIsRefused() {
        Duration negative = Duration.ofMillis(-1);

        assertThatThrownBy(() -> new HighlightBeat.FieldMove(EMPTY_SCENE, negative))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("-1");
    }

    @Test
    void theFieldBeatsRefuseAMissingScene() {
        assertThatThrownBy(() -> new HighlightBeat.FieldShown(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new HighlightBeat.FieldMove(null, Duration.ZERO))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void aFieldMoveRefusesAMissingDuration() {
        assertThatThrownBy(() -> new HighlightBeat.FieldMove(EMPTY_SCENE, null))
                .isInstanceOf(NullPointerException.class);
    }
}
