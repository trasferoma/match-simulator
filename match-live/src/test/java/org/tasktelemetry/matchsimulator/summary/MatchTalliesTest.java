package org.tasktelemetry.matchsimulator.summary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class MatchTalliesTest {

    private static PlayerTally tally(String team, String player) {
        return new PlayerTally(team, player, 90, 1, 0, 0);
    }

    @Test
    void noneHasBothListsEmpty() {
        MatchTallies none = MatchTallies.none();

        assertThat(none.home()).isEmpty();
        assertThat(none.away()).isEmpty();
    }

    @Test
    void theListsKeepTheOrderOfTheSides() {
        PlayerTally first = tally("Reds", "Rossi");
        PlayerTally second = tally("Reds", "Bianchi");
        PlayerTally third = tally("Blues", "Verdi");

        MatchTallies match = new MatchTallies(List.of(first, second), List.of(third));

        assertThat(match.home()).containsExactly(first, second);
        assertThat(match.away()).containsExactly(third);
    }

    @Test
    void theListsAreCopiedAndCannotBeModified() {
        List<PlayerTally> source = new ArrayList<>(List.of(tally("Reds", "Rossi")));
        MatchTallies match = new MatchTallies(source, List.of());

        source.add(tally("Reds", "Bianchi"));

        assertThat(match.home()).hasSize(1);
        assertThatThrownBy(() -> match.home().add(tally("Reds", "Verdi")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theListsMustNotBeNull() {
        assertThatThrownBy(() -> new MatchTallies(null, List.of())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new MatchTallies(List.of(), null)).isInstanceOf(NullPointerException.class);
    }
}
