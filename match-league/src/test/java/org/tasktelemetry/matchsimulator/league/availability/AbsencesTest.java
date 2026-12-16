package org.tasktelemetry.matchsimulator.league.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

class AbsencesTest {

    private static final PlayerId ROSSI = PlayerId.of(1);
    private static final PlayerId BIANCHI = PlayerId.of(2);
    private static final PlayerId VERDI = PlayerId.of(3);
    private static final PlayerId OTHER_ROSSI = PlayerId.of(4);
    private static final Absence SUSPENDED_UNTIL_10 = new Absence(AbsenceCause.SUSPENDED, 10);
    private static final Absence INJURED_UNTIL_20 = new Absence(AbsenceCause.INJURED, 20);

    @Test
    void thereAreNoAbsencesInTheEmptyRegister() {
        Absences none = Absences.none();

        assertThat(none.entries()).isEmpty();
        assertThat(none.absenceOf(ROSSI)).isEmpty();
        assertThat(none.isAbsentAt(ROSSI, 1)).isFalse();
    }

    @Test
    void anAbsenceIsFoundByPlayerId() {
        Absences absences = Absences.none().with(ROSSI, SUSPENDED_UNTIL_10);

        assertThat(absences.absenceOf(ROSSI)).contains(SUSPENDED_UNTIL_10);
        assertThat(absences.absenceOf(BIANCHI)).isEmpty();
    }

    @Test
    void twoPlayersWithTheSameNameInDifferentTeamsAreDifferentIds() {
        Absences absences = Absences.none().with(ROSSI, SUSPENDED_UNTIL_10);

        assertThat(absences.absenceOf(OTHER_ROSSI)).isEmpty();
        assertThat(absences.isAbsentAt(OTHER_ROSSI, 5)).isFalse();
    }

    @Test
    void addingAnAbsenceLeavesTheOriginalRegisterUntouched() {
        Absences original = Absences.none();

        Absences updated = original.with(ROSSI, SUSPENDED_UNTIL_10);

        assertThat(original.entries()).isEmpty();
        assertThat(updated.entries()).hasSize(1);
        assertThat(Absences.none().entries()).isEmpty();
    }

    @Test
    void entriesKeepTheInsertionOrder() {
        Absences absences = Absences.none()
                .with(VERDI, INJURED_UNTIL_20)
                .with(ROSSI, SUSPENDED_UNTIL_10)
                .with(BIANCHI, INJURED_UNTIL_20);

        assertThat(absences.entries()).extracting(Absences.Entry::playerId)
                .containsExactly(VERDI, ROSSI, BIANCHI);
        assertThat(absences.entries().get(1))
                .isEqualTo(new Absences.Entry(ROSSI, SUSPENDED_UNTIL_10));
    }

    @Test
    void anAbsenceIsKnownToTheRoundItEndsOn() {
        Absences absences = Absences.none().with(ROSSI, SUSPENDED_UNTIL_10);

        assertThat(absences.isAbsentAt(ROSSI, 9)).isTrue();
        assertThat(absences.isAbsentAt(ROSSI, 10)).isFalse();
    }

    @Test
    void retainingKeepsOnlyTheAbsencesThatSatisfyThePredicateInTheSameOrder() {
        Absences absences = Absences.none()
                .with(ROSSI, SUSPENDED_UNTIL_10)
                .with(BIANCHI, INJURED_UNTIL_20)
                .with(VERDI, SUSPENDED_UNTIL_10);

        Absences injuredOnly = absences.retaining(absence -> absence.cause() == AbsenceCause.INJURED);

        assertThat(injuredOnly.entries()).extracting(Absences.Entry::playerId).containsExactly(BIANCHI);
        assertThat(absences.entries()).hasSize(3);
    }

    @Test
    void entriesCannotBeUsedToChangeTheRegister() {
        Absences absences = Absences.none().with(ROSSI, SUSPENDED_UNTIL_10);
        List<Absences.Entry> exposed = absences.entries();

        assertThatThrownBy(exposed::clear)
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void twoRegistersWithTheSameAbsencesAreEqual() {
        Absences first = Absences.none().with(ROSSI, SUSPENDED_UNTIL_10);
        Absences second = Absences.none().with(ROSSI, SUSPENDED_UNTIL_10);

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
        assertThat(first).isNotEqualTo(Absences.none());
    }

    @Test
    void nullArgumentsAreRejected() {
        Absences none = Absences.none();

        assertThatNullPointerException().isThrownBy(() -> none.absenceOf(null))
                .withMessageContaining("player id");
        assertThatNullPointerException().isThrownBy(() -> none.with(null, SUSPENDED_UNTIL_10))
                .withMessageContaining("player id");
        assertThatNullPointerException().isThrownBy(() -> none.with(ROSSI, null))
                .withMessageContaining("absence");
        assertThatNullPointerException().isThrownBy(() -> none.retaining(null))
                .withMessageContaining("predicate");
    }

    @Test
    void anAbsenceCountsTheRoundsThatAreLeft() {
        Absence absence = new Absence(AbsenceCause.SUSPENDED, 10);

        assertThat(absence.roundsLeftAt(8)).isEqualTo(2);
        assertThat(absence.roundsLeftAt(9)).isEqualTo(1);
        assertThat(absence.roundsLeftAt(10)).isZero();
        assertThat(absence.isAbsentAt(9)).isTrue();
        assertThat(absence.isAbsentAt(10)).isFalse();
    }

    @Test
    void anAbsenceNeedsACause() {
        assertThatNullPointerException().isThrownBy(() -> new Absence(null, 3))
                .withMessageContaining("cause");
    }
}
