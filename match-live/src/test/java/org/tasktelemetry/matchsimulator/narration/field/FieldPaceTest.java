package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class FieldPaceTest {

    private static final Duration ANY = Duration.ofMillis(100);

    private final FieldPace pace = FieldPace.defaults();

    @Test
    void thirtySecondsOfGameTakeEightHundredAndFortyMilliseconds() {
        Duration move = pace.fullMatchMoveOf(30);

        assertThat(move).isEqualTo(Duration.ofMillis(840));
    }

    @Test
    void aMoveShorterThanTheMinimumLastsTheMinimum() {
        assertThat(pace.fullMatchMoveOf(0)).isEqualTo(pace.fullMatchMoveMinimum());
        assertThat(pace.fullMatchMoveOf(1)).isEqualTo(pace.fullMatchMoveMinimum());
    }

    @Test
    void aMoveLongerThanTheMaximumLastsTheMaximum() {
        assertThat(pace.fullMatchMoveOf(600)).isEqualTo(pace.fullMatchMoveMaximum());
    }

    @Test
    void theDurationGrowsWithTheGameSecondsBetweenTheLimits() {
        Duration shorter = pace.fullMatchMoveOf(20);
        Duration longer = pace.fullMatchMoveOf(30);

        assertThat(longer).isGreaterThan(shorter);
    }

    @Test
    void theProportionalDurationIsRounded() {
        FieldPace fractional = new FieldPace(31.58, Duration.ZERO, Duration.ofSeconds(10), ANY, ANY, ANY, ANY);

        assertThat(fractional.fullMatchMoveOf(10)).isEqualTo(Duration.ofMillis(316));
    }

    @Test
    void negativeGameSecondsAreRefused() {
        assertThatThrownBy(() -> pace.fullMatchMoveOf(-1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("-1");
    }

    @Test
    void theDefaultsGiveTheReplayAndTheOpeningPauses() {
        assertThat(pace.replayEventMove()).isEqualTo(Duration.ofMillis(1200));
        assertThat(pace.replayStepPause()).isEqualTo(Duration.ofMillis(350));
        assertThat(pace.replayOpeningPause()).isEqualTo(Duration.ofMillis(700));
        assertThat(pace.afterChancePause()).isEqualTo(Duration.ofMillis(1500));
    }

    @Test
    void theMillisecondsPerGameSecondMustBeAboveZeroAndFinite() {
        assertThatThrownBy(() -> new FieldPace(0.0, ANY, ANY, ANY, ANY, ANY, ANY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("millisPerGameSecond");
        assertThatThrownBy(() -> new FieldPace(Double.NaN, ANY, ANY, ANY, ANY, ANY, ANY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("millisPerGameSecond");
        assertThatThrownBy(() -> new FieldPace(Double.POSITIVE_INFINITY, ANY, ANY, ANY, ANY, ANY, ANY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("millisPerGameSecond");
    }

    @Test
    void theMinimumMoveMustNotBeAboveTheMaximum() {
        Duration minimum = Duration.ofMillis(900);
        Duration maximum = Duration.ofMillis(300);

        assertThatThrownBy(() -> new FieldPace(32.0, minimum, maximum, ANY, ANY, ANY, ANY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fullMatchMoveMinimum");
    }

    @Test
    void everyDurationMustNotBeNegativeAndNamesItsParameter() {
        Duration negative = Duration.ofMillis(-1);

        assertThatThrownBy(() -> new FieldPace(32.0, negative, ANY, ANY, ANY, ANY, ANY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fullMatchMoveMinimum");
        assertThatThrownBy(() -> new FieldPace(32.0, ANY, ANY, negative, ANY, ANY, ANY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("replayEventMove");
        assertThatThrownBy(() -> new FieldPace(32.0, ANY, ANY, ANY, negative, ANY, ANY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("replayStepPause");
        assertThatThrownBy(() -> new FieldPace(32.0, ANY, ANY, ANY, ANY, negative, ANY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("replayOpeningPause");
        assertThatThrownBy(() -> new FieldPace(32.0, ANY, ANY, ANY, ANY, ANY, negative))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("afterChancePause");
    }

    @Test
    void aMissingDurationNamesItsParameter() {
        assertThatThrownBy(() -> new FieldPace(32.0, ANY, ANY, null, ANY, ANY, ANY))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("replayEventMove");
    }
}
