package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class MovementProfileTest {

    @Test
    void theDefaultsMoveTwoTeamsPerBoundaryWeakWhoGoesUpAndStrongWhoGoesDown() {
        MovementProfile defaults = MovementProfile.defaults();

        assertThat(defaults.promotedPerBoundary()).isEqualTo(2);
        assertThat(defaults.tierOfPromoted()).isEqualTo(TeamTier.WEAK);
        assertThat(defaults.tierOfRelegated()).isEqualTo(TeamTier.STRONG);
    }

    @Test
    void aNullTierOfPromotedIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new MovementProfile(2, null, TeamTier.STRONG))
                .withMessageContaining("promoted");
    }

    @Test
    void aNullTierOfRelegatedIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new MovementProfile(2, TeamTier.WEAK, null))
                .withMessageContaining("relegated");
    }
}
