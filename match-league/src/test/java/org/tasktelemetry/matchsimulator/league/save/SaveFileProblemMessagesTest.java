package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class SaveFileProblemMessagesTest {

    private static final Object[] FOUR_ARGUMENTS = {"uno", "due", "tre", "quattro"};

    private final UserMessages italian = SaveFileErrors.italianMessages();

    @Test
    void everySaveFileProblemHasItsItalianMessage() {
        for (SaveFileProblem problem : SaveFileProblem.values()) {
            assertThat(italian.has(problem)).as(problem.name()).isTrue();
        }
    }

    @Test
    void everySaveFileMessageIsFilledWithoutLeavingPlaceholders() {
        for (SaveFileProblem problem : SaveFileProblem.values()) {
            assertThat(italian.text(problem, FOUR_ARGUMENTS)).as(problem.name()).doesNotContain("{");
        }
    }

    @Test
    void theMessageFileHasNoKeyWithoutAProblem() {
        assertThat(italian.keys()).hasSize(SaveFileProblem.values().length);
    }
}
