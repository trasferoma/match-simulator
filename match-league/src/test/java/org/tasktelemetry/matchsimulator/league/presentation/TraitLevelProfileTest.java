package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;

class TraitLevelProfileTest {

    private final TraitLevelProfile defaults = TraitLevelProfile.defaults();

    @Test
    void theDefaultThresholdsAreFortyAndSixty() {
        assertThat(defaults.lowBelow()).isEqualTo(40);
        assertThat(defaults.highFrom()).isEqualTo(60);
    }

    @Test
    void valuesBelowTheLowThresholdAreLow() {
        assertThat(defaults.levelOf(DevelopmentTraits.MIN_VALUE)).isEqualTo(TraitLevel.LOW);
        assertThat(defaults.levelOf(39)).isEqualTo(TraitLevel.LOW);
    }

    @Test
    void valuesFromTheLowThresholdToJustBelowTheHighOnesAreMedium() {
        assertThat(defaults.levelOf(40)).isEqualTo(TraitLevel.MEDIUM);
        assertThat(defaults.levelOf(59)).isEqualTo(TraitLevel.MEDIUM);
    }

    @Test
    void theNeutralValueIsMedium() {
        assertThat(defaults.levelOf(DevelopmentTraits.NEUTRAL_VALUE)).isEqualTo(TraitLevel.MEDIUM);
    }

    @Test
    void valuesFromTheHighThresholdAreHigh() {
        assertThat(defaults.levelOf(60)).isEqualTo(TraitLevel.HIGH);
        assertThat(defaults.levelOf(DevelopmentTraits.MAX_VALUE)).isEqualTo(TraitLevel.HIGH);
    }

    @Test
    void theThresholdsComeFromTheProfile() {
        TraitLevelProfile stricter = new TraitLevelProfile(20, 90);

        assertThat(stricter.levelOf(30)).isEqualTo(TraitLevel.MEDIUM);
        assertThat(stricter.levelOf(80)).isEqualTo(TraitLevel.MEDIUM);
        assertThat(stricter.levelOf(19)).isEqualTo(TraitLevel.LOW);
        assertThat(stricter.levelOf(90)).isEqualTo(TraitLevel.HIGH);
    }

    @Test
    void thresholdsOutsideTheTraitScaleAreRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> new TraitLevelProfile(0, 60))
                .withMessage("low below threshold must be between 1 and 100, was 0");
        assertThatIllegalArgumentException().isThrownBy(() -> new TraitLevelProfile(40, 101))
                .withMessage("high from threshold must be between 1 and 100, was 101");
    }

    @Test
    void aLowThresholdAboveTheHighOneIsRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> new TraitLevelProfile(70, 60))
                .withMessage("low below threshold must not exceed high from threshold, were 70 and 60");
    }
}
