package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class DevelopmentTraitsProfileTest {

    @Test
    void theDefaultsRunFromTwentyToEightyAroundTheNeutralValue() {
        DevelopmentTraitsProfile profile = DevelopmentTraitsProfile.defaults();

        assertThat(profile.minimumTrait()).isEqualTo(20);
        assertThat(profile.maximumTrait()).isEqualTo(80);
    }

    @Test
    void aTraitBelowTheScaleIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DevelopmentTraitsProfile(0, 80))
                .withMessageContaining("minimum trait");
    }

    @Test
    void aTraitAboveTheScaleIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DevelopmentTraitsProfile(20, 101))
                .withMessageContaining("maximum trait");
    }

    @Test
    void aMinimumAboveTheMaximumIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DevelopmentTraitsProfile(60, 40))
                .withMessageContaining("must not exceed");
    }

    @Test
    void aSingleValueProfileIsAccepted() {
        DevelopmentTraitsProfile profile = new DevelopmentTraitsProfile(50, 50);

        assertThat(profile.minimumTrait()).isEqualTo(profile.maximumTrait());
    }
}
