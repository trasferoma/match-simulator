package org.tasktelemetry.matchsimulator.league.availability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.NumberedTeams;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;

class AvailabilityRulesTest {

    private final AvailabilityRules rules = new AvailabilityRules();
    private final Squad alphaSquad = RosterSquads.fullRoster("Alpha");
    private final LeagueTeam alpha = NumberedTeams.numbered(alphaSquad);
    private final Player defender = RosterSquads.player(alphaSquad, Role.DEFENDER, 2);
    private final Player forward = RosterSquads.player(alphaSquad, Role.FORWARD, 1);

    @Test
    void withoutAbsencesNobodyIsUnavailable() {
        assertThat(rules.unavailableOf(alpha, Absences.none(), 5)).isEmpty();
    }

    @Test
    void theUnavailablePlayersAreTheAbsentOnesInRosterOrder() {
        Absences absences = Absences.none()
                .with(idOf(forward), new Absence(AbsenceCause.INJURED, 9))
                .with(idOf(defender), new Absence(AbsenceCause.SUSPENDED, 7));

        List<Player> unavailable = rules.unavailableOf(alpha, absences, 5);

        assertThat(unavailable).containsExactly(defender, forward);
    }

    @Test
    void anAbsenceEndsExactlyOnTheReturnRound() {
        Absences absences = Absences.none().with(idOf(defender), new Absence(AbsenceCause.SUSPENDED, 7));

        assertThat(rules.unavailableOf(alpha, absences, 6)).containsExactly(defender);
        assertThat(rules.unavailableOf(alpha, absences, 7)).isEmpty();
    }

    @Test
    void theAbsencesOfAPlayerOfAnotherTeamAreIgnoredEvenForTheSamePlayerName() {
        Absences absences = Absences.none().with(PlayerId.of(1000), new Absence(AbsenceCause.INJURED, 20));

        assertThat(rules.unavailableOf(alpha, absences, 5)).isEmpty();
    }

    @Test
    void theUnavailablePlayersAreNeverReplacedNorCalledBack() {
        Absences absences = Absences.none().with(idOf(defender), new Absence(AbsenceCause.INJURED, 20));

        List<Player> unavailable = rules.unavailableOf(alpha, absences, 5);

        assertThat(unavailable).hasSize(1);
        assertThat(alphaSquad.players()).hasSize(18).contains(defender);
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException().isThrownBy(() -> rules.unavailableOf(null, Absences.none(), 1))
                .withMessageContaining("team");
        assertThatNullPointerException().isThrownBy(() -> rules.unavailableOf(alpha, null, 1))
                .withMessageContaining("absences");
    }

    private PlayerId idOf(Player player) {
        return NumberedTeams.idOf(alpha, player);
    }
}
