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
        "LEAGUE_WON, JOY", "PROMOTION, JOY", "RELEGATION, DISAPPOINTMENT", "CUP_WON, JOY", "CUP_FINAL_REACHED, JOY",
        "LEADER_BEATEN, JOY", "CUP_UPSET_WIN, JOY", "CUP_UPSET_LOSS, DISAPPOINTMENT",
        "UNBEATEN_BY_HIGHER_AT_LOW_APPROVAL, JOY", "UNBEATEN_BY_HIGHER_AT_MEDIUM_APPROVAL, JOY",
        "UNBEATEN_BY_HIGHER_AT_HIGH_APPROVAL, JOY", "LOST_TO_LOWER_AT_LOW_APPROVAL, DISAPPOINTMENT",
        "LOST_TO_LOWER_AT_MEDIUM_APPROVAL, DISAPPOINTMENT", "LOST_TO_LOWER_AT_HIGH_APPROVAL, DISAPPOINTMENT",
        "RISE_AT_LOW_APPROVAL, JOY", "RISE_AT_MEDIUM_APPROVAL, JOY", "RISE_AT_HIGH_APPROVAL, JOY",
        "DROP_AT_LOW_APPROVAL, DISAPPOINTMENT", "DROP_AT_MEDIUM_APPROVAL, DISAPPOINTMENT",
        "DROP_AT_HIGH_APPROVAL, DISAPPOINTMENT"})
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
    @EnumSource(value = ManagementMessageReason.class, names = {"LEAGUE_WON", "CUP_WON", "CUP_FINAL_REACHED"},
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
