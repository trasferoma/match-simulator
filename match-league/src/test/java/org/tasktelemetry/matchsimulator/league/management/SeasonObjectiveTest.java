package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class SeasonObjectiveTest {

    @Test
    void anExpectedPositionBelowOneIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SeasonObjective(0, 2, 20))
                .withMessageContaining("expected position must be at least 1");
    }

    @Test
    void aTargetMoreThanOnePlaceBeforeTheExpectedPositionIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SeasonObjective(5, 3, 20))
                .withMessageContaining("more than one place before the expected position 5");
    }

    @Test
    void aTargetOnePlaceBeforeTheExpectedPositionIsAccepted() {
        SeasonObjective objective = new SeasonObjective(5, 4, 20);

        assertThat(objective.targetPosition()).isEqualTo(4);
    }

    @Test
    void aTargetBelowOneIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SeasonObjective(1, 0, 20))
                .withMessageContaining("target position must be at least 1");
    }

    @Test
    void aTargetBeyondTheGroupIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SeasonObjective(5, 21, 20))
                .withMessageContaining("group size must not be below the target position 21");
    }

    @Test
    void aTargetEqualToTheExpectedPositionAndToTheGroupSizeIsAccepted() {
        SeasonObjective objective = new SeasonObjective(20, 20, 20);

        assertThat(objective.targetPosition()).isEqualTo(20);
    }

    @Test
    void thePositionOnTheTargetIsReached() {
        SeasonObjective objective = new SeasonObjective(5, 7, 20);

        assertThat(objective.isReachedBy(7)).isTrue();
    }

    @Test
    void thePositionsBeforeTheTargetAreReached() {
        SeasonObjective objective = new SeasonObjective(5, 7, 20);

        assertThat(objective.isReachedBy(1)).isTrue();
        assertThat(objective.isReachedBy(6)).isTrue();
    }

    @Test
    void thePositionJustBeyondTheTargetIsNotReached() {
        SeasonObjective objective = new SeasonObjective(5, 7, 20);

        assertThat(objective.isReachedBy(8)).isFalse();
        assertThat(objective.isReachedBy(20)).isFalse();
    }

    @Test
    void aPositionBelowOneIsRejected() {
        SeasonObjective objective = new SeasonObjective(5, 7, 20);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> objective.isReachedBy(0))
                .withMessageContaining("position must be at least 1");
    }
}
