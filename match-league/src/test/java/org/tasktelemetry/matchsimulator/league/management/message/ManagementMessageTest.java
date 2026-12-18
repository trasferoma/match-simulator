package org.tasktelemetry.matchsimulator.league.management.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class ManagementMessageTest {

    @ParameterizedTest
    @CsvSource({
        "PROMOTION, JOY", "RELEGATION, DISAPPOINTMENT", "CUP_WON, JOY", "CUP_FINAL_REACHED, JOY",
        "LEADER_BEATEN, JOY", "CUP_UPSET_WIN, JOY", "CUP_UPSET_LOSS, DISAPPOINTMENT",
        "LEAGUE_UPSET_WIN, JOY", "LEAGUE_UPSET_LOSS, DISAPPOINTMENT"})
    void theMoodIsTheExpectedOneOfTheReason(ManagementMessageReason reason, ManagementMessageMood expected) {
        ManagementMessage message = new ManagementMessage(reason, argumentsOf(reason.argumentCount()));

        assertThat(message.mood()).isEqualTo(expected);
    }

    @ParameterizedTest
    @EnumSource(ManagementMessageReason.class)
    void anArgumentCountDifferentFromTheReasonOneIsRejected(ManagementMessageReason reason) {
        List<String> tooMany = argumentsOf(reason.argumentCount() + 1);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ManagementMessage(reason, tooMany))
                .withMessageContaining(reason.toString());
    }

    @ParameterizedTest
    @EnumSource(value = ManagementMessageReason.class, names = {"CUP_WON", "CUP_FINAL_REACHED"},
            mode = EnumSource.Mode.EXCLUDE)
    void aNullArgumentIsRejected(ManagementMessageReason reason) {
        List<String> arguments = new ArrayList<>(Collections.nCopies(reason.argumentCount(), "x"));
        arguments.set(0, null);

        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementMessage(reason, arguments))
                .withMessageContaining(reason.toString());
    }

    @Test
    void aNullReasonIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementMessage(null, List.of()))
                .withMessageContaining("reason");
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ManagementMessage(ManagementMessageReason.CUP_WON, null))
                .withMessageContaining("arguments");
    }

    @Test
    void theArgumentsAreCopied() {
        List<String> arguments = new ArrayList<>(Arrays.asList("Parma"));
        ManagementMessage message = new ManagementMessage(ManagementMessageReason.CUP_UPSET_WIN, arguments);

        arguments.add("extra");

        assertThat(message.arguments()).containsExactly("Parma");
    }

    private static List<String> argumentsOf(int count) {
        return Collections.nCopies(count, "x");
    }
}
