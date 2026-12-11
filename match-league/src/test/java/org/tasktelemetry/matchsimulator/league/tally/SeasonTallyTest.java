package org.tasktelemetry.matchsimulator.league.tally;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SeasonTallyTest {

    @Test
    void plusAddsTheFiveFields() {
        SeasonTally first = new SeasonTally(1, 90, 2, 90, 1);
        SeasonTally second = new SeasonTally(1, 45, 1, 30, 3);

        SeasonTally total = first.plus(second);

        assertThat(total).isEqualTo(new SeasonTally(2, 135, 3, 120, 4));
    }

    @Test
    void atLeastOneMatchIsNeeded() {
        assertThatThrownBy(() -> new SeasonTally(0, 0, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("matches");
    }

    @Test
    void minutesGoalsAndGoalsConcededMustNotBeNegative() {
        assertThatThrownBy(() -> new SeasonTally(1, -1, 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("minutes");
        assertThatThrownBy(() -> new SeasonTally(1, 90, -1, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goals");
        assertThatThrownBy(() -> new SeasonTally(1, 90, 0, 90, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goals conceded");
    }

    @Test
    void goalkeeperMinutesStayBetweenZeroAndTheMinutes() {
        assertThatThrownBy(() -> new SeasonTally(1, 90, 0, 91, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("goalkeeper minutes");
    }

    @Test
    void goalsConcededAreAcceptedWithZeroGoalkeeperMinutes() {
        SeasonTally tally = new SeasonTally(1, 0, 0, 0, 1);

        assertThat(tally.goalsConceded()).isEqualTo(1);
        assertThat(tally.goalkeeperMinutes()).isZero();
    }
}
