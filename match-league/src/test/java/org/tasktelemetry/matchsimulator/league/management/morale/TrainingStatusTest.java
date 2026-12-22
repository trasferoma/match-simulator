package org.tasktelemetry.matchsimulator.league.management.morale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TrainingStatusTest {

    private final TrainingProfile profile = TrainingProfile.defaults();

    @ParameterizedTest
    @CsvSource({"4,3", "3,2", "2,1", "1,0", "0,0"})
    void everyUserMatchTakesOneMatchOffTheWaitDownToFree(int before, int after) {
        TrainingStatus status = new TrainingStatus(Optional.empty(), before);

        assertThat(status.afterUserMatch().matchesUntilAvailable()).isEqualTo(after);
    }

    @Test
    void aChoiceWaitsForTheNextMatchAndThenTheWholePause() {
        TrainingStatus chosen = TrainingStatus.free().choosing(TrainingChoice.REST, profile);

        assertThat(chosen.pendingChoice()).contains(TrainingChoice.REST);
        assertThat(chosen.matchesUntilAvailable()).isEqualTo(4);
        assertThat(chosen.isFree()).isFalse();

        TrainingStatus played = chosen.afterUserMatch();

        assertThat(played.pendingChoice()).isEmpty();
        assertThat(played.matchesUntilAvailable()).isEqualTo(3);
    }

    @Test
    void theStatusIsFreeAgainAfterThePause() {
        TrainingStatus status = TrainingStatus.free().choosing(TrainingChoice.EXTRA_TRAINING, profile);

        for (int match = 0; match < 4; match++) {
            status = status.afterUserMatch();
        }

        assertThat(status).isEqualTo(TrainingStatus.free());
    }

    @Test
    void aNewChoiceIsRejectedWhileTheStatusIsNotFree() {
        TrainingStatus pausing = new TrainingStatus(Optional.empty(), 2);

        assertThatThrownBy(() -> pausing.choosing(TrainingChoice.REST, profile))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aPendingChoiceWithoutWaitIsRejected() {
        assertThatThrownBy(() -> new TrainingStatus(Optional.of(TrainingChoice.REST), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
