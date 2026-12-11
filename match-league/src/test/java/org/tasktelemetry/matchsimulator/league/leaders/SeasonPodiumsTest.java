package org.tasktelemetry.matchsimulator.league.leaders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class SeasonPodiumsTest {

    private static GroupPodium emptyPodium(String division, int index) {
        return new GroupPodium(division, index, List.of(), List.of());
    }

    @Test
    void podiumOfNeedsADivision() {
        SeasonPodiums podiums = SeasonPodiums.none();

        assertThatThrownBy(() -> podiums.podiumOf(null, 0)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void groupsKeepTheOrderTheyWereGiven() {
        GroupPodium serieB = emptyPodium("Serie B", 0);
        GroupPodium serieA = emptyPodium("Serie A", 0);

        SeasonPodiums podiums = new SeasonPodiums(List.of(serieB, serieA));

        assertThat(podiums.groups()).containsExactly(serieB, serieA);
    }

    @Test
    void sameIndexInDifferentDivisionsIsNotARepeat() {
        SeasonPodiums podiums = new SeasonPodiums(List.of(emptyPodium("Serie A", 0), emptyPodium("Serie B", 0)));

        assertThat(podiums.podiumOf("Serie B", 0)).isPresent();
        assertThat(podiums.groups()).hasSize(2);
    }

    @Test
    void podiumsCannotBeBuiltWithoutTheGroupList() {
        assertThatThrownBy(() -> new SeasonPodiums(null)).isInstanceOf(NullPointerException.class);
    }
}
