package org.tasktelemetry.matchsimulator.league.leaders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class LeadersProfileTest {

    @Test
    void defaultsAreThreeTenFiftyAndNinety() {
        LeadersProfile defaults = LeadersProfile.defaults();

        assertThat(defaults).isEqualTo(new LeadersProfile(3, 10, 50, 90));
    }

    @Test
    void thePodiumNeedsAtLeastOnePlace() {
        assertThatThrownBy(() -> new LeadersProfile(0, 10, 50, 90))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("podium size");
    }

    @Test
    void theShownRowsCannotBeFewerThanThePodium() {
        assertThatThrownBy(() -> new LeadersProfile(3, 2, 50, 90))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("shown rows");
        assertThat(new LeadersProfile(3, 3, 50, 90).shownRows()).isEqualTo(3);
    }

    @Test
    void thePercentIsBetweenOneAndOneHundred() {
        assertThatThrownBy(() -> new LeadersProfile(3, 10, 0, 90))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("percent");
        assertThatThrownBy(() -> new LeadersProfile(3, 10, 101, 90))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("percent");
        assertThat(new LeadersProfile(3, 10, 100, 90).goalkeeperMinimumMinutesPercent()).isEqualTo(100);
    }

    @Test
    void theMinutesPerRoundAreAtLeastOne() {
        assertThatThrownBy(() -> new LeadersProfile(3, 10, 50, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("minutes per round");
    }
}
