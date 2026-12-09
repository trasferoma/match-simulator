package org.tasktelemetry.matchsimulator.league.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.InjurySeverity;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.summary.MatchIncident;

class AbsenceRecorderTest {

    private static final String TEAM = "Alpha";

    private final AbsenceRecorder recorder = new AbsenceRecorder(AvailabilityProfile.defaults());
    private final Player rossi = RosterSquads.outsider("Rossi", Role.DEFENDER);
    private final Player bianchi = RosterSquads.outsider("Bianchi", Role.MIDFIELDER);
    private final Player verdi = RosterSquads.outsider("Verdi", Role.FORWARD);

    @Test
    void aPlayerSentOffInRoundSevenMissesRoundsEightAndNineAndIsBackInRoundTen() {
        Absences absences = recorder.record(Absences.none(), 7, List.of(sentOff(rossi)));

        Absence absence = absences.of(TEAM, "Rossi").orElseThrow();
        assertThat(absence.cause()).isEqualTo(AbsenceCause.SUSPENDED);
        assertThat(absence.returnRound()).isEqualTo(10);
        assertThat(absences.isAbsentAt(TEAM, "Rossi", 8)).isTrue();
        assertThat(absences.isAbsentAt(TEAM, "Rossi", 9)).isTrue();
        assertThat(absences.isAbsentAt(TEAM, "Rossi", 10)).isFalse();
    }

    @Test
    void aLightInjuryMissesOneRoundAMediumFourAndASeriousTwelve() {
        List<TeamIncident> incidents = List.of(
                injured(rossi, InjurySeverity.LIGHT),
                injured(bianchi, InjurySeverity.MEDIUM),
                injured(verdi, InjurySeverity.SERIOUS));

        Absences absences = recorder.record(Absences.none(), 7, incidents);

        assertThat(absences.of(TEAM, "Rossi").orElseThrow()).isEqualTo(new Absence(AbsenceCause.INJURED, 9));
        assertThat(absences.of(TEAM, "Bianchi").orElseThrow()).isEqualTo(new Absence(AbsenceCause.INJURED, 12));
        assertThat(absences.of(TEAM, "Verdi").orElseThrow()).isEqualTo(new Absence(AbsenceCause.INJURED, 20));
    }

    @Test
    void theDurationsComeFromTheProfile() {
        AvailabilityProfile longSuspension = new AvailabilityProfile(5, AvailabilityProfile.defaults().injuryRounds());
        AbsenceRecorder custom = new AbsenceRecorder(longSuspension);

        Absences absences = custom.record(Absences.none(), 7, List.of(sentOff(rossi)));

        assertThat(absences.of(TEAM, "Rossi").orElseThrow().returnRound()).isEqualTo(13);
    }

    @Test
    void incidentsAreRegisteredInTheOrderTheyArrive() {
        Absences absences = recorder.record(Absences.none(), 7,
                List.of(injured(verdi, InjurySeverity.LIGHT), sentOff(rossi)));

        assertThat(absences.entries()).extracting(Absences.Entry::playerName).containsExactly("Verdi", "Rossi");
    }

    @Test
    void absencesAlreadyBackByTheNextRoundAreDropped() {
        Absences current = Absences.none()
                .with(TEAM, "Rossi", new Absence(AbsenceCause.SUSPENDED, 8))
                .with(TEAM, "Bianchi", new Absence(AbsenceCause.INJURED, 9))
                .with(TEAM, "Verdi", new Absence(AbsenceCause.INJURED, 12));

        Absences updated = recorder.record(current, 7, List.of());

        assertThat(updated.entries()).extracting(Absences.Entry::playerName).containsExactly("Bianchi", "Verdi");
    }

    @Test
    void anAbsenceEndingOnTheNextRoundIsDroppedAndOneEndingAfterItIsKept() {
        Absences current = Absences.none()
                .with(TEAM, "Rossi", new Absence(AbsenceCause.SUSPENDED, 8))
                .with(TEAM, "Bianchi", new Absence(AbsenceCause.SUSPENDED, 9));

        Absences updated = recorder.record(current, 7, List.of());

        assertThat(updated.of(TEAM, "Rossi")).isEmpty();
        assertThat(updated.of(TEAM, "Bianchi")).isPresent();
    }

    @Test
    void anIncidentOfAPlayerWhoWasAlreadyAbsentIsAProgramError() {
        Absences current = Absences.none().with(TEAM, "Rossi", new Absence(AbsenceCause.INJURED, 12));

        assertThatThrownBy(() -> recorder.record(current, 7, List.of(sentOff(rossi))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Rossi")
                .hasMessageContaining(TEAM)
                .hasMessageContaining("round 7");
    }

    @Test
    void anIncidentOfAPlayerWhoWasToReturnNextRoundIsStillAProgramError() {
        Absences current = Absences.none().with(TEAM, "Rossi", new Absence(AbsenceCause.SUSPENDED, 8));

        assertThatThrownBy(() -> recorder.record(current, 7, List.of(sentOff(rossi))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void twoIncidentsOfTheSamePlayerInTheSameRoundAreAProgramError() {
        List<TeamIncident> twice = List.of(injured(rossi, InjurySeverity.LIGHT), sentOff(rossi));

        assertThatThrownBy(() -> recorder.record(Absences.none(), 7, twice))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Rossi");
    }

    @Test
    void aPlayerWhoseAbsenceIsOverCanHaveANewIncident() {
        Absences current = Absences.none().with(TEAM, "Rossi", new Absence(AbsenceCause.SUSPENDED, 7));

        Absences updated = recorder.record(current, 7, List.of(sentOff(rossi)));

        assertThat(updated.of(TEAM, "Rossi").orElseThrow().returnRound()).isEqualTo(10);
    }

    @Test
    void theSamePlayerNameInAnotherTeamIsADifferentPlayer() {
        Absences current = Absences.none().with("Beta", "Rossi", new Absence(AbsenceCause.INJURED, 30));

        Absences updated = recorder.record(current, 7, List.of(sentOff(rossi)));

        assertThat(updated.of("Beta", "Rossi")).isPresent();
        assertThat(updated.of(TEAM, "Rossi")).isPresent();
    }

    @Test
    void theCurrentRegisterIsNotChanged() {
        Absences current = Absences.none().with(TEAM, "Bianchi", new Absence(AbsenceCause.INJURED, 8));

        recorder.record(current, 7, List.of(sentOff(rossi)));

        assertThat(current.entries()).hasSize(1);
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException().isThrownBy(() -> new AbsenceRecorder(null))
                .withMessageContaining("profile");
        assertThatNullPointerException().isThrownBy(() -> recorder.record(null, 1, List.of()))
                .withMessageContaining("current absences");
        assertThatNullPointerException().isThrownBy(() -> recorder.record(Absences.none(), 1, null))
                .withMessageContaining("incidents");
    }

    private TeamIncident sentOff(Player player) {
        return new TeamIncident(TEAM, new MatchIncident.SentOff(MatchSide.HOME, player));
    }

    private TeamIncident injured(Player player, InjurySeverity severity) {
        return new TeamIncident(TEAM, new MatchIncident.Injured(MatchSide.HOME, player, severity));
    }
}
