package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class ApprovalChangeTest {

    @Test
    void aZeroChangeIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ApprovalChange(ApprovalReason.MATCH_DRAWN, 0, List.of()))
                .withMessageContaining("must not be zero");
    }

    @Test
    void aNegativeChangeIsAccepted() {
        ApprovalChange change = new ApprovalChange(ApprovalReason.MATCH_LOST, -53, List.of("Parma", "0", "1"));

        assertThat(change.deltaTenths()).isEqualTo(-53);
    }

    @Test
    void aNullReasonIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ApprovalChange(null, 10, List.of()))
                .withMessageContaining("reason");
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ApprovalChange(ApprovalReason.MATCH_WON, 10, null))
                .withMessageContaining("arguments");
    }

    @Test
    void aNullArgumentIsRejected() {
        List<String> arguments = Arrays.asList("Parma", null);

        assertThatNullPointerException()
                .isThrownBy(() -> new ApprovalChange(ApprovalReason.MATCH_WON, 10, arguments));
    }

    @Test
    void theArgumentsAreCopied() {
        List<String> arguments = new ArrayList<>(List.of("Parma"));
        ApprovalChange change = new ApprovalChange(ApprovalReason.CUP_TIE_WON, 10, arguments);

        arguments.add("extra");

        assertThat(change.arguments()).containsExactly("Parma");
    }
}
