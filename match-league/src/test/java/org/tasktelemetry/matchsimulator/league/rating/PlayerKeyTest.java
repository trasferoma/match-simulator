package org.tasktelemetry.matchsimulator.league.rating;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PlayerKeyTest {

    @Test
    void theSameNameInTwoTeamsGivesTwoDifferentKeys() {
        PlayerKey inReds = new PlayerKey("Reds", "Rossi");
        PlayerKey inBlues = new PlayerKey("Blues", "Rossi");

        assertThat(inReds).isNotEqualTo(inBlues);
        assertThat(inReds).isEqualTo(new PlayerKey("Reds", "Rossi"));
    }

    @Test
    void keysAreOrderedByTeamThenByPlayerName() {
        PlayerKey blues = new PlayerKey("Blues", "Zeta");
        PlayerKey redsFirst = new PlayerKey("Reds", "Alfa");
        PlayerKey redsSecond = new PlayerKey("Reds", "Beta");

        assertThat(blues).isLessThan(redsFirst);
        assertThat(redsFirst).isLessThan(redsSecond);
    }

    @Test
    void aBlankOrMissingPartIsRejected() {
        assertThatThrownBy(() -> new PlayerKey(" ", "Rossi"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("player key team name must not be blank");
        assertThatThrownBy(() -> new PlayerKey("Reds", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("player key player name must not be blank");
        assertThatNullPointerException().isThrownBy(() -> new PlayerKey(null, "Rossi"));
        assertThatNullPointerException().isThrownBy(() -> new PlayerKey("Reds", null));
    }
}
