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
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.summary.MatchIncident;

class AbsenceRecorderTest {

    private static final String TEAM = "Alpha";
    private static final String OTHER_TEAM = "Beta";

    private final AbsenceRecorder recorder = new AbsenceRecorder(AvailabilityProfile.defaults());
    private final League league = new League(1L,
            List.of(RosterSquads.groupOfFour("A", 1, TEAM, OTHER_TEAM, "Gamma", "Delta")), null);
    private final Player rossi = playerOf(TEAM, Role.DEFENDER);
    private final Player bianchi = playerOf(TEAM, Role.MIDFIELDER);
    private final Player verdi = playerOf(TEAM, Role.FORWARD);
    private final PlayerId rossiId = league.idOf(TEAM, rossi.name());
    private final PlayerId bianchiId = league.idOf(TEAM, bianchi.name());
    private final PlayerId verdiId = league.idOf(TEAM, verdi.name());

    @Test
    void aPlayerSentOffInRoundSevenMissesRoundsEightAndNineAndIsBackInRoundTen() {
        Absences absences = recorder.record(league, Absences.none(), 7, List.of(sentOff(rossi)));

        Absence absence = absences.absenceOf(rossiId).orElseThrow();
        assertThat(absence.cause()).isEqualTo(AbsenceCause.SUSPENDED);
        assertThat(absence.returnRound()).isEqualTo(10);
        assertThat(absences.isAbsentAt(rossiId, 8)).isTrue();
        assertThat(absences.isAbsentAt(rossiId, 9)).isTrue();
        assertThat(absences.isAbsentAt(rossiId, 10)).isFalse();
    }

    @Test
    void aLightInjuryMissesOneRoundAMediumFourAndASeriousTwelve() {
        List<TeamIncident> incidents = List.of(
                injured(rossi, InjurySeverity.LIGHT),
                injured(bianchi, InjurySeverity.MEDIUM),
                injured(verdi, InjurySeverity.SERIOUS));

        Absences absences = recorder.record(league, Absences.none(), 7, incidents);

        assertThat(absences.absenceOf(rossiId).orElseThrow()).isEqualTo(new Absence(AbsenceCause.INJURED, 9));
        assertThat(absences.absenceOf(bianchiId).orElseThrow()).isEqualTo(new Absence(AbsenceCause.INJURED, 12));
        assertThat(absences.absenceOf(verdiId).orElseThrow()).isEqualTo(new Absence(AbsenceCause.INJURED, 20));
    }

    @Test
    void theDurationsComeFromTheProfile() {
        AvailabilityProfile longSuspension = new AvailabilityProfile(5, AvailabilityProfile.defaults().injuryRounds());
        AbsenceRecorder custom = new AbsenceRecorder(longSuspension);

        Absences absences = custom.record(league, Absences.none(), 7, List.of(sentOff(rossi)));

        assertThat(absences.absenceOf(rossiId).orElseThrow().returnRound()).isEqualTo(13);
    }

    @Test
    void incidentsAreRegisteredInTheOrderTheyArrive() {
        Absences absences = recorder.record(league, Absences.none(), 7,
                List.of(injured(verdi, InjurySeverity.LIGHT), sentOff(rossi)));

        assertThat(absences.entries()).extracting(Absences.Entry::playerId)
                .containsExactly(verdiId, rossiId);
    }

    @Test
    void absencesAlreadyBackByTheNextRoundAreDropped() {
        Absences current = Absences.none()
                .with(rossiId, new Absence(AbsenceCause.SUSPENDED, 8))
                .with(bianchiId, new Absence(AbsenceCause.INJURED, 9))
                .with(verdiId, new Absence(AbsenceCause.INJURED, 12));

        Absences updated = recorder.record(league, current, 7, List.of());

        assertThat(updated.entries()).extracting(Absences.Entry::playerId)
                .containsExactly(bianchiId, verdiId);
    }

    @Test
    void anAbsenceEndingOnTheNextRoundIsDroppedAndOneEndingAfterItIsKept() {
        Absences current = Absences.none()
                .with(rossiId, new Absence(AbsenceCause.SUSPENDED, 8))
                .with(bianchiId, new Absence(AbsenceCause.SUSPENDED, 9));

        Absences updated = recorder.record(league, current, 7, List.of());

        assertThat(updated.absenceOf(rossiId)).isEmpty();
        assertThat(updated.absenceOf(bianchiId)).isPresent();
    }

    @Test
    void anIncidentOfAPlayerWhoWasAlreadyAbsentIsAProgramError() {
        Absences current = Absences.none().with(rossiId, new Absence(AbsenceCause.INJURED, 12));

        assertThatThrownBy(() -> recorder.record(league, current, 7, List.of(sentOff(rossi))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(rossi.name())
                .hasMessageContaining(TEAM)
                .hasMessageContaining("round 7");
    }

    @Test
    void anIncidentOfAPlayerWhoWasToReturnNextRoundIsStillAProgramError() {
        Absences current = Absences.none().with(rossiId, new Absence(AbsenceCause.SUSPENDED, 8));

        assertThatThrownBy(() -> recorder.record(league, current, 7, List.of(sentOff(rossi))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void twoIncidentsOfTheSamePlayerInTheSameRoundAreAProgramError() {
        List<TeamIncident> twice = List.of(injured(rossi, InjurySeverity.LIGHT), sentOff(rossi));

        assertThatThrownBy(() -> recorder.record(league, Absences.none(), 7, twice))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(rossi.name());
    }

    @Test
    void aPlayerWhoseAbsenceIsOverCanHaveANewIncident() {
        Absences current = Absences.none().with(rossiId, new Absence(AbsenceCause.SUSPENDED, 7));

        Absences updated = recorder.record(league, current, 7, List.of(sentOff(rossi)));

        assertThat(updated.absenceOf(rossiId).orElseThrow().returnRound()).isEqualTo(10);
    }

    @Test
    void aPlayerOfAnotherTeamIsADifferentPlayer() {
        PlayerId otherTeamPlayer = league.idOf(OTHER_TEAM, playerOf(OTHER_TEAM, Role.DEFENDER).name());
        Absences current = Absences.none().with(otherTeamPlayer, new Absence(AbsenceCause.INJURED, 30));

        Absences updated = recorder.record(league, current, 7, List.of(sentOff(rossi)));

        assertThat(updated.absenceOf(otherTeamPlayer)).isPresent();
        assertThat(updated.absenceOf(rossiId)).isPresent();
    }

    @Test
    void theCurrentRegisterIsNotChanged() {
        Absences current = Absences.none().with(bianchiId, new Absence(AbsenceCause.INJURED, 8));

        recorder.record(league, current, 7, List.of(sentOff(rossi)));

        assertThat(current.entries()).hasSize(1);
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException().isThrownBy(() -> new AbsenceRecorder(null))
                .withMessageContaining("profile");
        assertThatNullPointerException().isThrownBy(() -> recorder.record(null, Absences.none(), 1, List.of()))
                .withMessageContaining("league");
        assertThatNullPointerException().isThrownBy(() -> recorder.record(league, null, 1, List.of()))
                .withMessageContaining("current absences");
        assertThatNullPointerException().isThrownBy(() -> recorder.record(league, Absences.none(), 1, null))
                .withMessageContaining("incidents");
    }

    private Player playerOf(String teamName, Role role) {
        List<Player> players = league.teamNamed(teamName).squad().players();
        return players.stream()
                .filter(player -> player.role() == role)
                .findFirst()
                .orElseThrow();
    }

    private TeamIncident sentOff(Player player) {
        return new TeamIncident(TEAM, new MatchIncident.SentOff(MatchSide.HOME, player));
    }

    private TeamIncident injured(Player player, InjurySeverity severity) {
        return new TeamIncident(TEAM, new MatchIncident.Injured(MatchSide.HOME, player, severity));
    }
}
