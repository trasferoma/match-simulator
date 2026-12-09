package org.tasktelemetry.matchsimulator.league.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;

class AvailabilityRulesTest {

    private final AvailabilityRules rules = new AvailabilityRules();
    private final Squad alpha = RosterSquads.fullRoster("Alpha");
    private final Player defender = RosterSquads.player(alpha, Role.DEFENDER, 2);
    private final Player forward = RosterSquads.player(alpha, Role.FORWARD, 1);

    @Test
    void withoutAbsencesNobodyIsUnavailable() {
        assertThat(rules.unavailableOf(alpha, Absences.none(), 5)).isEmpty();
    }

    @Test
    void theUnavailablePlayersAreTheAbsentOnesInRosterOrder() {
        Absences absences = Absences.none()
                .with("Alpha", forward.name(), new Absence(AbsenceCause.INJURED, 9))
                .with("Alpha", defender.name(), new Absence(AbsenceCause.SUSPENDED, 7));

        List<Player> unavailable = rules.unavailableOf(alpha, absences, 5);

        assertThat(unavailable).containsExactly(defender, forward);
    }

    @Test
    void anAbsenceEndsExactlyOnTheReturnRound() {
        Absences absences = Absences.none().with("Alpha", defender.name(), new Absence(AbsenceCause.SUSPENDED, 7));

        assertThat(rules.unavailableOf(alpha, absences, 6)).containsExactly(defender);
        assertThat(rules.unavailableOf(alpha, absences, 7)).isEmpty();
    }

    @Test
    void theAbsencesOfAnotherTeamAreIgnoredEvenForTheSamePlayerName() {
        Absences absences = Absences.none().with("Beta", defender.name(), new Absence(AbsenceCause.INJURED, 20));

        assertThat(rules.unavailableOf(alpha, absences, 5)).isEmpty();
    }

    @Test
    void theUnavailablePlayersAreNeverReplacedNorCalledBack() {
        Absences absences = Absences.none().with("Alpha", defender.name(), new Absence(AbsenceCause.INJURED, 20));

        List<Player> unavailable = rules.unavailableOf(alpha, absences, 5);

        assertThat(unavailable).hasSize(1);
        assertThat(alpha.players()).hasSize(18).contains(defender);
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException().isThrownBy(() -> rules.unavailableOf(null, Absences.none(), 1))
                .withMessageContaining("squad");
        assertThatNullPointerException().isThrownBy(() -> rules.unavailableOf(alpha, null, 1))
                .withMessageContaining("absences");
    }
}
