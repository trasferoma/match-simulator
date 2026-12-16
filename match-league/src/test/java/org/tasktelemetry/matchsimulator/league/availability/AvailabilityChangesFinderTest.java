package org.tasktelemetry.matchsimulator.league.availability;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.NumberedTeams;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class AvailabilityChangesFinderTest {

    private static final String TEAM = "a1";
    private static final String OTHER_TEAM = "a2";
    private static final int CLOSED_ROUND = 3;

    private final AvailabilityChangesFinder finder = new AvailabilityChangesFinder();
    private final Squad squad = RosterSquads.fullRoster(TEAM);
    private final LeagueTeam team = NumberedTeams.numbered(squad, TeamTier.MEDIUM, 1);
    private final LeagueTeam otherTeam = NumberedTeams.numbered(RosterSquads.fullRoster(OTHER_TEAM), TeamTier.MEDIUM, 1001);
    private final String keeper = nameOf(Role.GOALKEEPER, 1);
    private final String defender = nameOf(Role.DEFENDER, 1);
    private final String midfielder = nameOf(Role.MIDFIELDER, 1);
    private final String forward = nameOf(Role.FORWARD, 1);

    @Test
    void whoReturnsFromAnInjuryInTheNextRoundIsReturning() {
        Absences before = Absences.none().with(idOf(defender), new Absence(AbsenceCause.INJURED, 4));

        AvailabilityChanges changes = finder.find(before, Absences.none(), team, CLOSED_ROUND);

        assertThat(changes.returning()).containsExactly(new ReturningPlayer(defender, AbsenceCause.INJURED));
        assertThat(changes.newlyInjured()).isEmpty();
        assertThat(changes.newlySuspended()).isEmpty();
    }

    @Test
    void whoReturnsFromASuspensionInTheNextRoundIsReturning() {
        Absences before = Absences.none().with(idOf(midfielder), new Absence(AbsenceCause.SUSPENDED, 4));

        AvailabilityChanges changes = finder.find(before, Absences.none(), team, CLOSED_ROUND);

        assertThat(changes.returning()).containsExactly(new ReturningPlayer(midfielder, AbsenceCause.SUSPENDED));
    }

    @Test
    void whoIsStillAbsentAfterTheRoundIsNeitherReturningNorNew() {
        Absence stillAbsent = new Absence(AbsenceCause.INJURED, 6);
        Absences before = Absences.none().with(idOf(defender), stillAbsent);
        Absences after = Absences.none().with(idOf(defender), stillAbsent);

        AvailabilityChanges changes = finder.find(before, after, team, CLOSED_ROUND);

        assertThat(changes.isEmpty()).isTrue();
    }

    @Test
    void whoLeavesTheAbsencesBeforeTheirReturnRoundIsNotReturning() {
        Absences before = Absences.none().with(idOf(defender), new Absence(AbsenceCause.INJURED, 6));

        AvailabilityChanges changes = finder.find(before, Absences.none(), team, CLOSED_ROUND);

        assertThat(changes.returning()).isEmpty();
    }

    @Test
    void aNewInjuryMissesTheRoundsFromTheNextOneToTheReturnRound() {
        Absences after = Absences.none()
                .with(idOf(defender), new Absence(AbsenceCause.INJURED, 5))
                .with(idOf(midfielder), new Absence(AbsenceCause.INJURED, 7));

        AvailabilityChanges changes = finder.find(Absences.none(), after, team, CLOSED_ROUND);

        assertThat(changes.newlyInjured()).containsExactly(
                new NewAbsence(defender, AbsenceCause.INJURED, 1),
                new NewAbsence(midfielder, AbsenceCause.INJURED, 3));
        assertThat(changes.newlySuspended()).isEmpty();
        assertThat(changes.returning()).isEmpty();
    }

    @Test
    void aNewSuspensionGoesToTheSuspendedGroupWithItsDuration() {
        Absences after = Absences.none().with(idOf(forward), new Absence(AbsenceCause.SUSPENDED, 6));

        AvailabilityChanges changes = finder.find(Absences.none(), after, team, CLOSED_ROUND);

        assertThat(changes.newlySuspended()).containsExactly(new NewAbsence(forward, AbsenceCause.SUSPENDED, 2));
        assertThat(changes.newlyInjured()).isEmpty();
    }

    @Test
    void whoWasAlreadyAbsentBeforeTheRoundIsNotNew() {
        Absences before = Absences.none().with(idOf(defender), new Absence(AbsenceCause.INJURED, 6));
        Absences after = Absences.none().with(idOf(defender), new Absence(AbsenceCause.SUSPENDED, 8));

        AvailabilityChanges changes = finder.find(before, after, team, CLOSED_ROUND);

        assertThat(changes.isEmpty()).isTrue();
    }

    @Test
    void anAbsenceThatEndsBeforeTheNextRoundIsNotNew() {
        Absences after = Absences.none().with(idOf(defender), new Absence(AbsenceCause.INJURED, 4));

        AvailabilityChanges changes = finder.find(Absences.none(), after, team, CLOSED_ROUND);

        assertThat(changes.newlyInjured()).isEmpty();
    }

    @Test
    void theAbsencesOfAnotherTeamAreIgnored() {
        String otherDefender = RosterSquads.player(otherTeam.squad(), Role.DEFENDER, 1).name();
        PlayerId otherDefenderId = otherTeam.idOf(otherDefender);
        String otherKeeper = RosterSquads.player(otherTeam.squad(), Role.GOALKEEPER, 1).name();
        PlayerId otherKeeperId = otherTeam.idOf(otherKeeper);
        Absences before = Absences.none().with(otherDefenderId, new Absence(AbsenceCause.INJURED, 4));
        Absences after = Absences.none().with(otherKeeperId, new Absence(AbsenceCause.SUSPENDED, 6));

        AvailabilityChanges changes = finder.find(before, after, team, CLOSED_ROUND);

        assertThat(changes.isEmpty()).isTrue();
    }

    @Test
    void everyListFollowsTheRosterOrder() {
        Absences before = Absences.none()
                .with(idOf(forward), new Absence(AbsenceCause.INJURED, 4))
                .with(idOf(keeper), new Absence(AbsenceCause.SUSPENDED, 4));
        Absences after = Absences.none()
                .with(idOf(midfielder), new Absence(AbsenceCause.INJURED, 6))
                .with(idOf(defender), new Absence(AbsenceCause.INJURED, 6));

        AvailabilityChanges changes = finder.find(before, after, team, CLOSED_ROUND);

        assertThat(changes.returning()).containsExactly(
                new ReturningPlayer(keeper, AbsenceCause.SUSPENDED),
                new ReturningPlayer(forward, AbsenceCause.INJURED));
        assertThat(changes.newlyInjured()).containsExactly(
                new NewAbsence(defender, AbsenceCause.INJURED, 2),
                new NewAbsence(midfielder, AbsenceCause.INJURED, 2));
    }

    private PlayerId idOf(String playerName) {
        return team.idOf(playerName);
    }

    private String nameOf(Role role, int number) {
        return RosterSquads.player(squad, role, number).name();
    }
}
