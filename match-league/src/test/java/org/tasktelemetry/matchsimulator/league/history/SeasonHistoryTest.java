package org.tasktelemetry.matchsimulator.league.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;

class SeasonHistoryTest {

    @Test
    void theEmptyHistoryHasNoRecords() {
        SeasonHistory empty = SeasonHistory.empty();

        assertThat(empty.isEmpty()).isTrue();
        assertThat(empty.records()).isEmpty();
    }

    @Test
    void withAddsTheRecordAtTheEndAndLeavesTheOriginalUnchanged() {
        SeasonHistory empty = SeasonHistory.empty();

        SeasonHistory one = empty.with(record(1));
        SeasonHistory two = one.with(record(3));

        assertThat(empty.isEmpty()).isTrue();
        assertThat(one.records()).containsExactly(record(1));
        assertThat(two.records()).containsExactly(record(1), record(3));
        assertThat(two.isEmpty()).isFalse();
    }

    @Test
    void withRefusesANumberNotGreaterThanTheLast() {
        SeasonHistory history = SeasonHistory.empty().with(record(2));

        assertThatThrownBy(() -> history.with(record(2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("history season numbers must be strictly increasing: season 2 does not follow season 2");
        assertThatThrownBy(() -> history.with(record(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("strictly increasing");
    }

    @Test
    void ofAcceptsAnIncreasingListAndAnEmptyOne() {
        SeasonHistory history = SeasonHistory.of(List.of(record(1), record(2), record(5)));

        assertThat(history.records()).containsExactly(record(1), record(2), record(5));
        assertThat(SeasonHistory.of(List.of())).isEqualTo(SeasonHistory.empty());
    }

    @Test
    void ofRefusesAListNotStrictlyIncreasing() {
        assertThatThrownBy(() -> SeasonHistory.of(List.of(record(2), record(1))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("strictly increasing");
        assertThatThrownBy(() -> SeasonHistory.of(List.of(record(1), record(1))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("strictly increasing");
    }

    @Test
    void ofCopiesTheListSoLaterChangesDoNotShowThrough() {
        List<SeasonRecord> source = new ArrayList<>(List.of(record(1)));

        SeasonHistory history = SeasonHistory.of(source);
        source.add(record(2));

        assertThat(history.records()).containsExactly(record(1));
    }

    @Test
    void theRecordsCannotBeModifiedFromOutside() {
        SeasonHistory history = SeasonHistory.of(List.of(record(1)));
        List<SeasonRecord> records = history.records();
        SeasonRecord extra = record(2);

        assertThatThrownBy(() -> records.add(extra)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void twoHistoriesWithTheSameRecordsAreEqual() {
        SeasonHistory first = SeasonHistory.empty().with(record(1)).with(record(2));
        SeasonHistory second = SeasonHistory.of(List.of(record(1), record(2)));

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
        assertThat(first).isNotEqualTo(SeasonHistory.of(List.of(record(1))));
    }

    private static SeasonRecord record(int seasonNumber) {
        return new SeasonRecord(seasonNumber, RatingLedger.EMPTY, Optional.empty());
    }
}
