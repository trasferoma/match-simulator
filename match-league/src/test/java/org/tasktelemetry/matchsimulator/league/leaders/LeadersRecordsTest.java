package org.tasktelemetry.matchsimulator.league.leaders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

class LeadersRecordsTest {

    private static final PlayerKey ROSSI = new PlayerKey("Reds", "Rossi");
    private static final PlayerId ROSSI_ID = PlayerId.of(1);

    private static ScorerRow scorer(int position) {
        return new ScorerRow(position, ROSSI_ID, ROSSI, 5, 900, 10);
    }

    private static GoalkeeperRow goalkeeper(int position) {
        return new GoalkeeperRow(position, ROSSI_ID, ROSSI, 4, 900, 40, 10);
    }

    private static GroupPodium podium(String division, int index) {
        return new GroupPodium(division, index, List.of(scorer(1)), List.of(goalkeeper(1)));
    }

    @Test
    void aScorerRowNeedsAPlayerAndPositiveCounts() {
        assertThatThrownBy(() -> new ScorerRow(1, null, ROSSI, 5, 900, 10)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ScorerRow(1, ROSSI_ID, null, 5, 900, 10)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ScorerRow(0, ROSSI_ID, ROSSI, 5, 900, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("position");
        assertThatThrownBy(() -> new ScorerRow(1, ROSSI_ID, ROSSI, -1, 900, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goals");
        assertThatThrownBy(() -> new ScorerRow(1, ROSSI_ID, ROSSI, 5, 900, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("matches");
    }

    @Test
    void aGoalkeeperRowNeedsGoalkeeperMinutes() {
        assertThatThrownBy(() -> new GoalkeeperRow(1, null, ROSSI, 4, 900, 40, 10))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new GoalkeeperRow(1, ROSSI_ID, ROSSI, 4, 0, 0, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goalkeeper minutes");
        assertThatThrownBy(() -> new GoalkeeperRow(1, ROSSI_ID, null, 4, 900, 40, 10))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void aPodiumKeepsAtMostThreePlacesPerRanking() {
        List<ScorerRow> four = List.of(scorer(1), scorer(2), scorer(3), scorer(4));

        assertThatThrownBy(() -> new GroupPodium("Serie A", 0, four, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at most 3");
    }

    @Test
    void aPodiumNeedsPositionsConsecutiveFromOne() {
        assertThatThrownBy(() -> new GroupPodium("Serie A", 0, List.of(scorer(2)), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("consecutive");
        assertThatThrownBy(() -> new GroupPodium("Serie A", 0, List.of(), List.of(goalkeeper(1), goalkeeper(3))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("consecutive");
    }

    @Test
    void anEmptyPodiumIsAllowed() {
        GroupPodium empty = new GroupPodium("Serie A", 0, List.of(), List.of());

        assertThat(empty.scorers()).isEmpty();
        assertThat(empty.goalkeepers()).isEmpty();
    }

    @Test
    void aPodiumCopiesItsLists() {
        List<ScorerRow> source = new ArrayList<>(List.of(scorer(1)));
        GroupPodium podium = new GroupPodium("Serie A", 0, source, List.of());

        source.add(scorer(2));

        assertThat(podium.scorers()).hasSize(1);
        assertThatThrownBy(() -> podium.scorers().add(scorer(2))).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void aPodiumNeedsANonBlankDivisionAndANonNegativeIndex() {
        assertThatThrownBy(() -> new GroupPodium(" ", 0, List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("division");
        assertThatThrownBy(() -> new GroupPodium("Serie A", -1, List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("index");
    }

    @Test
    void podiumOfFindsTheGroupByDivisionAndIndex() {
        GroupPodium first = podium("Serie A", 0);
        GroupPodium second = podium("Serie A", 1);

        SeasonPodiums podiums = new SeasonPodiums(List.of(first, second));

        assertThat(podiums.podiumOf("Serie A", 1)).contains(second);
        assertThat(podiums.podiumOf("Serie A", 0)).contains(first);
    }

    @Test
    void podiumOfAnUnknownGroupIsEmpty() {
        SeasonPodiums podiums = new SeasonPodiums(List.of(podium("Serie A", 0)));

        assertThat(podiums.podiumOf("Serie B", 0)).isEmpty();
        assertThat(podiums.podiumOf("Serie A", 5)).isEmpty();
        assertThat(SeasonPodiums.none().podiumOf("Serie A", 0)).isEmpty();
    }

    @Test
    void seasonPodiumsRejectARepeatedGroup() {
        List<GroupPodium> repeated = List.of(podium("Serie A", 0), podium("Serie A", 0));

        assertThatThrownBy(() -> new SeasonPodiums(repeated))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repeat");
    }

    @Test
    void seasonPodiumsCopyTheirGroupsAndNoneHasNoGroups() {
        List<GroupPodium> source = new ArrayList<>(List.of(podium("Serie A", 0)));
        SeasonPodiums podiums = new SeasonPodiums(source);

        source.add(podium("Serie A", 1));

        assertThat(podiums.groups()).hasSize(1);
        assertThat(SeasonPodiums.none().groups()).isEmpty();
    }
}
