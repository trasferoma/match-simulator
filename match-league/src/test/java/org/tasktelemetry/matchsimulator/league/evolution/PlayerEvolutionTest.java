package org.tasktelemetry.matchsimulator.league.evolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class PlayerEvolutionTest {

    private static final PlayerAttributes ATTRIBUTES = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
    private static final Player BEFORE = new Player("Rossi", Role.DEFENDER, 30, ATTRIBUTES);
    private static final Player AFTER = new Player("Rossi", Role.DEFENDER, 31, ATTRIBUTES);
    private static final AgeSteps STEPS = new AgeSteps(-2, -1, 0);

    @Test
    void anEvolutionKeepsTheTwoPlayersTheStepsAndTheResultsStep() {
        PlayerEvolution evolution = new PlayerEvolution(BEFORE, AFTER, STEPS, 1);

        assertThat(evolution.before()).isEqualTo(BEFORE);
        assertThat(evolution.after()).isEqualTo(AFTER);
        assertThat(evolution.ageSteps().physical()).isEqualTo(-2);
        assertThat(evolution.ageSteps().technical()).isEqualTo(-1);
        assertThat(evolution.ageSteps().experience()).isZero();
        assertThat(evolution.resultsStep()).isEqualTo(1);
    }

    @Test
    void aMissingPartIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> new PlayerEvolution(null, AFTER, STEPS, 0));
        assertThatNullPointerException().isThrownBy(() -> new PlayerEvolution(BEFORE, null, STEPS, 0));
        assertThatNullPointerException().isThrownBy(() -> new PlayerEvolution(BEFORE, AFTER, null, 0));
    }
}
