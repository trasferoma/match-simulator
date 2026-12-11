package org.tasktelemetry.matchsimulator.summary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PlayerTallyTest {

    @Test
    void aPlayerWhoEnteredAtTheLastMinuteMayHaveZeroMinutes() {
        assertThatCode(() -> new PlayerTally("Reds", "Rossi", 0, 0, 0, 0)).doesNotThrowAnyException();
    }

    @Test
    void aGoalkeeperWhoConcededKeepsHisGoalkeeperMinutes() {
        PlayerTally tally = new PlayerTally("Reds", "Neri", 90, 0, 60, 2);

        assertThat(tally.goalsConceded()).isEqualTo(2);
        assertThat(tally.goalkeeperMinutes()).isEqualTo(60);
    }

    @Test
    void namesMustNotBeNullOrBlank() {
        assertThatThrownBy(() -> new PlayerTally(null, "Rossi", 90, 0, 0, 0))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PlayerTally("Reds", null, 90, 0, 0, 0))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PlayerTally(" ", "Rossi", 90, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("team name");
        assertThatThrownBy(() -> new PlayerTally("Reds", "", 90, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("player name");
    }

    @Test
    void minutesAndGoalsMustNotBeNegative() {
        assertThatThrownBy(() -> new PlayerTally("Reds", "Rossi", -1, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("minutes");
        assertThatThrownBy(() -> new PlayerTally("Reds", "Rossi", 90, -1, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goals");
    }

    @Test
    void goalkeeperMinutesStayBetweenZeroAndTheMinutesPlayed() {
        assertThatThrownBy(() -> new PlayerTally("Reds", "Neri", 30, 0, 31, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goalkeeper minutes");
        assertThatThrownBy(() -> new PlayerTally("Reds", "Neri", 30, 0, -1, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goalkeeper minutes");
    }

    @Test
    void goalsConcededAreAcceptedWithZeroGoalkeeperMinutes() {
        PlayerTally tally = new PlayerTally("Reds", "Rossi", 0, 0, 0, 1);

        assertThat(tally.goalsConceded()).isEqualTo(1);
        assertThat(tally.goalkeeperMinutes()).isZero();
    }

    @Test
    void goalsConcededMustNotBeNegative() {
        assertThatThrownBy(() -> new PlayerTally("Reds", "Neri", 90, 0, 90, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goals conceded");
    }
}
