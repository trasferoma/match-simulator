package org.tasktelemetry.matchsimulator.league.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

class MissedRoundsLedgerTest {

    private static final PlayerId REDS_ROSSI = PlayerId.of(2);
    private static final PlayerId REDS_VERDI = PlayerId.of(3);
    private static final PlayerId BLUES_NERI = PlayerId.of(1);
    private static final List<PlayerId> USER_PLAYERS = List.of(REDS_ROSSI, REDS_VERDI);
    private static final Absence INJURED_UNTIL_4 = new Absence(AbsenceCause.INJURED, 4);

    @Test
    void theEmptyLedgerHasNoEntriesAndCountsZero() {
        MissedRoundsLedger empty = MissedRoundsLedger.EMPTY;

        assertThat(empty.entries()).isEmpty();
        assertThat(empty.roundsMissedBy(REDS_ROSSI)).isZero();
    }

    @Test
    void anAbsentUserPlayerGainsOneRoundAndAPlayerOfAnotherTeamIsNotCounted() {
        Absences absences = Absences.none()
                .with(REDS_ROSSI, INJURED_UNTIL_4)
                .with(BLUES_NERI, INJURED_UNTIL_4);

        MissedRoundsLedger updated = MissedRoundsLedger.EMPTY.withRound(absences, USER_PLAYERS, 2);

        assertThat(updated.roundsMissedBy(REDS_ROSSI)).isEqualTo(1);
        assertThat(updated.roundsMissedBy(BLUES_NERI)).isZero();
        assertThat(updated.entries().keySet()).containsExactly(REDS_ROSSI);
    }

    @Test
    void anAbsenceThatEndedBeforeTheRoundDoesNotCount() {
        Absences absences = Absences.none().with(REDS_ROSSI, INJURED_UNTIL_4);

        MissedRoundsLedger updated = MissedRoundsLedger.EMPTY.withRound(absences, USER_PLAYERS, 4);

        assertThat(updated.entries()).isEmpty();
    }

    @Test
    void roundsAccumulateOverTheClosedRounds() {
        Absences absences = Absences.none().with(REDS_ROSSI, INJURED_UNTIL_4);

        MissedRoundsLedger afterTwo = MissedRoundsLedger.EMPTY
                .withRound(absences, USER_PLAYERS, 2)
                .withRound(absences, USER_PLAYERS, 3);

        assertThat(afterTwo.roundsMissedBy(REDS_ROSSI)).isEqualTo(2);
    }

    @Test
    void withRoundLeavesTheOriginalLedgerUntouched() {
        Absences absences = Absences.none().with(REDS_ROSSI, INJURED_UNTIL_4);
        MissedRoundsLedger original = MissedRoundsLedger.EMPTY;

        MissedRoundsLedger updated = original.withRound(absences, USER_PLAYERS, 1);

        assertThat(original.entries()).isEmpty();
        assertThat(updated.entries()).hasSize(1);
        assertThat(MissedRoundsLedger.EMPTY.entries()).isEmpty();
    }

    @Test
    void theEntriesAreOrderedByPlayerIdWhateverTheInsertionOrder() {
        Map<PlayerId, Integer> entries = new LinkedHashMap<>();
        entries.put(REDS_VERDI, 1);
        entries.put(REDS_ROSSI, 2);
        entries.put(BLUES_NERI, 3);

        MissedRoundsLedger ledger = MissedRoundsLedger.of(entries);

        assertThat(ledger.entries().keySet()).containsExactly(BLUES_NERI, REDS_ROSSI, REDS_VERDI);
    }

    @Test
    void theEntriesCannotBeChangedFromOutside() {
        MissedRoundsLedger ledger = MissedRoundsLedger.of(Map.of(REDS_ROSSI, 1));

        assertThatThrownBy(() -> ledger.entries().put(REDS_VERDI, 1))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void changingTheSourceMapAfterwardsDoesNotChangeTheLedger() {
        Map<PlayerId, Integer> entries = new LinkedHashMap<>();
        entries.put(REDS_ROSSI, 1);
        MissedRoundsLedger ledger = MissedRoundsLedger.of(entries);

        entries.put(REDS_VERDI, 5);

        assertThat(ledger.entries().keySet()).containsExactly(REDS_ROSSI);
    }

    @Test
    void nullsAndNonPositiveRoundsAreRefused() {
        Map<PlayerId, Integer> withNullValue = new LinkedHashMap<>();
        withNullValue.put(REDS_ROSSI, null);
        Map<PlayerId, Integer> withZero = Map.of(REDS_ROSSI, 0);
        MissedRoundsLedger empty = MissedRoundsLedger.EMPTY;
        Absences none = Absences.none();

        assertThatNullPointerException().isThrownBy(() -> MissedRoundsLedger.of(null));
        assertThatNullPointerException().isThrownBy(() -> MissedRoundsLedger.of(withNullValue));
        assertThatThrownBy(() -> MissedRoundsLedger.of(withZero))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be positive");
        assertThatNullPointerException().isThrownBy(() -> empty.roundsMissedBy(null));
        assertThatNullPointerException().isThrownBy(() -> empty.withRound(null, USER_PLAYERS, 1));
        assertThatNullPointerException().isThrownBy(() -> empty.withRound(none, null, 1));
    }

    @Test
    void ledgersWithTheSameEntriesAreEqual() {
        MissedRoundsLedger first = MissedRoundsLedger.of(Map.of(REDS_ROSSI, 2));
        MissedRoundsLedger second = MissedRoundsLedger.of(Map.of(REDS_ROSSI, 2));
        MissedRoundsLedger other = MissedRoundsLedger.of(Map.of(REDS_ROSSI, 3));

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
        assertThat(first).isNotEqualTo(other);
    }
}
