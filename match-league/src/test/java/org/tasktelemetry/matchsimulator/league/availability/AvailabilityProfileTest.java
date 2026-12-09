package org.tasktelemetry.matchsimulator.league.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.EnumMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;

class AvailabilityProfileTest {

    @Test
    void theDefaultsAreTwoRoundsOfSuspensionAndOneFourTwelveRoundsOfInjury() {
        AvailabilityProfile defaults = AvailabilityProfile.defaults();

        assertThat(defaults.suspensionRounds()).isEqualTo(2);
        assertThat(defaults.roundsOf(InjurySeverity.LIGHT)).isEqualTo(1);
        assertThat(defaults.roundsOf(InjurySeverity.MEDIUM)).isEqualTo(4);
        assertThat(defaults.roundsOf(InjurySeverity.SERIOUS)).isEqualTo(12);
    }

    @Test
    void aSuspensionOfLessThanOneRoundIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AvailabilityProfile(0, injuryRounds(1, 4, 12)))
                .withMessageContaining("suspension rounds")
                .withMessageContaining("0");
    }

    @Test
    void anInjuryOfLessThanOneRoundIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AvailabilityProfile(2, injuryRounds(1, 0, 12)))
                .withMessageContaining("MEDIUM");
    }

    @Test
    void aSeverityWithoutRoundsIsRefused() {
        Map<InjurySeverity, Integer> incomplete = new EnumMap<>(InjurySeverity.class);
        incomplete.put(InjurySeverity.LIGHT, 1);
        incomplete.put(InjurySeverity.MEDIUM, 4);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new AvailabilityProfile(2, incomplete))
                .withMessageContaining("SERIOUS");
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException().isThrownBy(() -> new AvailabilityProfile(2, null))
                .withMessageContaining("injury rounds");
        assertThatNullPointerException().isThrownBy(() -> AvailabilityProfile.defaults().roundsOf(null))
                .withMessageContaining("severity");
    }

    @Test
    void theRoundsAreCopiedAndCannotBeChanged() {
        Map<InjurySeverity, Integer> source = injuryRounds(1, 4, 12);
        AvailabilityProfile profile = new AvailabilityProfile(2, source);

        source.put(InjurySeverity.LIGHT, 99);

        assertThat(profile.roundsOf(InjurySeverity.LIGHT)).isEqualTo(1);
        assertThatThrownBy(() -> profile.injuryRounds().put(InjurySeverity.LIGHT, 5))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    private Map<InjurySeverity, Integer> injuryRounds(int light, int medium, int serious) {
        Map<InjurySeverity, Integer> rounds = new EnumMap<>(InjurySeverity.class);
        rounds.put(InjurySeverity.LIGHT, light);
        rounds.put(InjurySeverity.MEDIUM, medium);
        rounds.put(InjurySeverity.SERIOUS, serious);
        return rounds;
    }
}
