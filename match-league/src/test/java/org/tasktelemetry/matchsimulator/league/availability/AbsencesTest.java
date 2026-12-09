package org.tasktelemetry.matchsimulator.league.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class AbsencesTest {

    private static final Absence SUSPENDED_UNTIL_10 = new Absence(AbsenceCause.SUSPENDED, 10);
    private static final Absence INJURED_UNTIL_20 = new Absence(AbsenceCause.INJURED, 20);

    @Test
    void thereAreNoAbsencesInTheEmptyRegister() {
        Absences none = Absences.none();

        assertThat(none.entries()).isEmpty();
        assertThat(none.of("Alpha", "Rossi")).isEmpty();
        assertThat(none.isAbsentAt("Alpha", "Rossi", 1)).isFalse();
    }

    @Test
    void anAbsenceIsFoundByTeamAndPlayer() {
        Absences absences = Absences.none().with("Alpha", "Rossi", SUSPENDED_UNTIL_10);

        assertThat(absences.of("Alpha", "Rossi")).contains(SUSPENDED_UNTIL_10);
        assertThat(absences.of("Alpha", "Bianchi")).isEmpty();
    }

    @Test
    void thePlayerIsAlwaysIdentifiedTogetherWithTheTeam() {
        Absences absences = Absences.none().with("Alpha", "Rossi", SUSPENDED_UNTIL_10);

        assertThat(absences.of("Beta", "Rossi")).isEmpty();
        assertThat(absences.isAbsentAt("Beta", "Rossi", 5)).isFalse();
    }

    @Test
    void addingAnAbsenceLeavesTheOriginalRegisterUntouched() {
        Absences original = Absences.none();

        Absences updated = original.with("Alpha", "Rossi", SUSPENDED_UNTIL_10);

        assertThat(original.entries()).isEmpty();
        assertThat(updated.entries()).hasSize(1);
        assertThat(Absences.none().entries()).isEmpty();
    }

    @Test
    void entriesKeepTheInsertionOrder() {
        Absences absences = Absences.none()
                .with("Beta", "Verdi", INJURED_UNTIL_20)
                .with("Alpha", "Rossi", SUSPENDED_UNTIL_10)
                .with("Alpha", "Bianchi", INJURED_UNTIL_20);

        assertThat(absences.entries()).extracting(Absences.Entry::playerName)
                .containsExactly("Verdi", "Rossi", "Bianchi");
        assertThat(absences.entries().get(1))
                .isEqualTo(new Absences.Entry("Alpha", "Rossi", SUSPENDED_UNTIL_10));
    }

    @Test
    void anAbsenceIsKnownToTheRoundItEndsOn() {
        Absences absences = Absences.none().with("Alpha", "Rossi", SUSPENDED_UNTIL_10);

        assertThat(absences.isAbsentAt("Alpha", "Rossi", 9)).isTrue();
        assertThat(absences.isAbsentAt("Alpha", "Rossi", 10)).isFalse();
    }

    @Test
    void retainingKeepsOnlyTheAbsencesThatSatisfyThePredicateInTheSameOrder() {
        Absences absences = Absences.none()
                .with("Alpha", "Rossi", SUSPENDED_UNTIL_10)
                .with("Alpha", "Bianchi", INJURED_UNTIL_20)
                .with("Beta", "Verdi", SUSPENDED_UNTIL_10);

        Absences injuredOnly = absences.retaining(absence -> absence.cause() == AbsenceCause.INJURED);

        assertThat(injuredOnly.entries()).extracting(Absences.Entry::playerName).containsExactly("Bianchi");
        assertThat(absences.entries()).hasSize(3);
    }

    @Test
    void entriesCannotBeUsedToChangeTheRegister() {
        Absences absences = Absences.none().with("Alpha", "Rossi", SUSPENDED_UNTIL_10);
        List<Absences.Entry> exposed = absences.entries();

        assertThatThrownBy(exposed::clear)
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void twoRegistersWithTheSameAbsencesAreEqual() {
        Absences first = Absences.none().with("Alpha", "Rossi", SUSPENDED_UNTIL_10);
        Absences second = Absences.none().with("Alpha", "Rossi", SUSPENDED_UNTIL_10);

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
        assertThat(first).isNotEqualTo(Absences.none());
    }

    @Test
    void nullArgumentsAreRejected() {
        Absences none = Absences.none();

        assertThatNullPointerException().isThrownBy(() -> none.of(null, "Rossi"))
                .withMessageContaining("team name");
        assertThatNullPointerException().isThrownBy(() -> none.of("Alpha", null))
                .withMessageContaining("player name");
        assertThatNullPointerException().isThrownBy(() -> none.with("Alpha", "Rossi", null))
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
