package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class CupTurnResultTest {

    private static CupTie homeWin(String home, String away) {
        return new CupTie(home, away, 1, 0, 0, 0, home, CupDecision.FULL_TIME);
    }

    @Test
    void survivorsAtStartCountTwoPerTieAndTheByes() {
        CupTurnResult result = new CupTurnResult(1, List.of(homeWin("A", "B"), homeWin("C", "D")), List.of("E"));

        assertThat(result.survivorsAtStart()).isEqualTo(5);
    }

    @Test
    void teamsThroughAreTheWinnersInTieOrderThenTheByes() {
        CupTie awayWin = new CupTie("C", "D", 0, 2, 0, 0, "D", CupDecision.FULL_TIME);
        CupTurnResult result = new CupTurnResult(1, List.of(homeWin("A", "B"), awayWin), List.of("E", "F"));

        assertThat(result.teamsThrough()).containsExactly("A", "D", "E", "F");
        assertThat(result.participants()).containsExactly("A", "B", "C", "D", "E", "F");
    }

    @Test
    void aTeamRepeatedBetweenTiesIsRejected() {
        assertThatThrownBy(() -> new CupTurnResult(1, List.of(homeWin("A", "B"), homeWin("C", "A")), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a team appears once in a cup turn, between ties and byes, repeated: A");
    }

    @Test
    void aTeamThatAlsoPassesTheTurnIsRejected() {
        assertThatThrownBy(() -> new CupTurnResult(1, List.of(homeWin("A", "B")), List.of("B")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repeated: B");
        assertThatThrownBy(() -> new CupTurnResult(1, List.of(homeWin("A", "B")), List.of("C", "C")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theTurnIsNumberedFromOneAndHasAtLeastOneTie() {
        assertThatThrownBy(() -> new CupTurnResult(0, List.of(homeWin("A", "B")), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a cup turn is numbered from 1, found 0");
        assertThatThrownBy(() -> new CupTurnResult(1, List.of(), List.of("A")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a cup turn needs at least one tie");
    }

    @Test
    void listsAreCopiedAndNotModifiable() {
        List<CupTie> ties = new ArrayList<>(List.of(homeWin("A", "B")));
        List<String> byes = new ArrayList<>(List.of("C"));
        CupTurnResult result = new CupTurnResult(1, ties, byes);
        ties.add(homeWin("D", "E"));
        byes.add("F");

        assertThat(result.ties()).hasSize(1);
        assertThat(result.byes()).containsExactly("C");
        assertThatThrownBy(() -> result.byes().add("G")).isInstanceOf(UnsupportedOperationException.class);
    }
}
