package org.tasktelemetry.matchsimulator.league.roster;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.market.ListingOutcome;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.market.PurchaseOutcome;

class RosterLimitRuleTest {

    private static final String CLUB = "Valdoria Dragons";

    private final RosterLimitRule rule = RosterLimitRule.of(MarketProfile.defaults().roster());

    @Test
    void anExitThatLeavesTheRosterBelowTheTotalMinimumIsRefused() {
        Squad squad = RosterSquads.squad(CLUB, 2, 5, 6, 5);
        String leaving = nameOf(squad, Role.MIDFIELDER, 1);

        assertThat(rule.exitRefusal(squad, List.of(leaving))).contains(ListingOutcome.BELOW_ROSTER_MINIMUM);
    }

    @Test
    void anExitThatLeavesARoleBelowItsMinimumIsRefusedWithTheRole() {
        Squad squad = RosterSquads.squad(CLUB, 3, 6, 6, 5);
        List<String> twoGoalkeepers = List.of(nameOf(squad, Role.GOALKEEPER, 1), nameOf(squad, Role.GOALKEEPER, 2));

        assertThat(rule.exitRefusal(squad, twoGoalkeepers)).contains(ListingOutcome.BELOW_ROLE_MINIMUM);
    }

    @Test
    void theRoleMinimumIsCheckedBeforeTheTotalMinimum() {
        Squad squad = RosterSquads.squad(CLUB, 2, 5, 5, 6);
        List<String> goalkeeper = List.of(nameOf(squad, Role.GOALKEEPER, 1));

        assertThat(rule.exitRefusal(squad, goalkeeper)).contains(ListingOutcome.BELOW_ROLE_MINIMUM);
    }

    @Test
    void thePlayersAlreadyForSaleCountAsLeaving() {
        Squad squad = RosterSquads.squad(CLUB, 3, 6, 6, 5);
        String alreadyListed = nameOf(squad, Role.GOALKEEPER, 3);
        String leaving = nameOf(squad, Role.GOALKEEPER, 2);

        assertThat(rule.exitRefusal(squad, List.of(leaving))).isEmpty();
        assertThat(rule.exitRefusal(squad, List.of(alreadyListed, leaving)))
                .contains(ListingOutcome.BELOW_ROLE_MINIMUM);
    }

    @Test
    void aRoleAlreadyBelowItsMinimumDoesNotBlockTheExitOfAnotherRole() {
        Squad squad = RosterSquads.squad(CLUB, 1, 7, 6, 5);
        List<String> defender = List.of(nameOf(squad, Role.DEFENDER, 1));

        assertThat(rule.exitRefusal(squad, defender)).isEmpty();
    }

    @Test
    void anExitThatKeepsTheMinimumsIsAllowed() {
        Squad squad = RosterSquads.squad(CLUB, 2, 6, 6, 5);
        List<String> defender = List.of(nameOf(squad, Role.DEFENDER, 1));

        assertThat(rule.exitRefusal(squad, defender)).isEmpty();
    }

    @Test
    void noOneLeavingIsNeverRefused() {
        Squad squad = RosterSquads.squad(CLUB, 1, 3, 3, 2);

        assertThat(rule.exitRefusal(squad, List.of())).isEmpty();
    }

    @Test
    void aNameThatIsNotInTheSquadIsRejected() {
        Squad squad = RosterSquads.fullRoster(CLUB);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> rule.exitRefusal(squad, List.of("Nobody Here")))
                .withMessageContaining("Nobody Here");
    }

    @Test
    void aFullRosterRefusesAnEntryAndOneBelowTheMaximumDoesNot() {
        Squad full = RosterSquads.squad(CLUB, 3, 8, 8, 6);
        Squad roomForOne = RosterSquads.squad(CLUB, 3, 8, 8, 5);

        assertThat(rule.isAtMaximum(full)).isTrue();
        assertThat(rule.entryRefusal(full)).contains(PurchaseOutcome.ROSTER_FULL);
        assertThat(rule.isAtMaximum(roomForOne)).isFalse();
        assertThat(rule.entryRefusal(roomForOne)).isEmpty();
    }

    @Test
    void thePlacesLeftAreTheMaximumMinusTheRosterAndNeverBelowZero() {
        Squad roomForFour = RosterSquads.squad(CLUB, 3, 7, 6, 5);
        Squad full = RosterSquads.squad(CLUB, 3, 8, 8, 6);
        Squad overTheMaximum = RosterSquads.squad(CLUB, 3, 8, 8, 7);

        assertThat(rule.placesLeft(roomForFour)).isEqualTo(4);
        assertThat(rule.placesLeft(full)).isZero();
        assertThat(rule.placesLeft(overTheMaximum)).isZero();
    }

    @Test
    void theRolesUnderTheirTargetComeInTheOrderOfTheRoles() {
        Squad squad = RosterSquads.squad(CLUB, 2, 6, 7, 3);

        assertThat(rule.rolesUnderTarget(squad)).containsExactly(Role.DEFENDER, Role.FORWARD);
    }

    @Test
    void aRosterOfSeventeenWithTheRolesAtTheirMinimumNeedsOneYoungsterInTheRoleFarthestFromItsTarget() {
        Squad squad = RosterSquads.squad(CLUB, 2, 6, 6, 3);

        assertThat(rule.isBelowMinimum(squad)).isTrue();
        assertThat(rule.roleToRestore(squad)).contains(Role.DEFENDER);
        assertThat(rule.replacementsNeeded(squad)).isEqualTo(1);
    }

    @Test
    void aRosterWithASingleGoalkeeperIsRestoredInGoal() {
        Squad squad = RosterSquads.squad(CLUB, 1, 6, 6, 5);

        assertThat(rule.isBelowMinimum(squad)).isTrue();
        assertThat(rule.roleToRestore(squad)).contains(Role.GOALKEEPER);
        assertThat(rule.replacementsNeeded(squad)).isEqualTo(1);
    }

    @Test
    void aRosterWithinTheMinimumsNeedsNothing() {
        Squad squad = RosterSquads.squad(CLUB, 2, 6, 6, 4);

        assertThat(rule.isBelowMinimum(squad)).isFalse();
        assertThat(rule.roleToRestore(squad)).isEmpty();
        assertThat(rule.replacementsNeeded(squad)).isZero();
    }

    @Test
    void theSurplusesCountTheMenAboveTheMinimumAndAboveTheTarget() {
        Squad squad = RosterSquads.squad(CLUB, 2, 9, 6, 4);

        assertThat(rule.surplusOverMinimum(squad, Role.DEFENDER)).isEqualTo(4);
        assertThat(rule.surplusOverMinimum(squad, Role.GOALKEEPER)).isZero();
        assertThat(rule.surplusOverTarget(squad, Role.DEFENDER)).isEqualTo(1);
        assertThat(rule.surplusOverTarget(squad, Role.MIDFIELDER)).isZero();
    }

    @Test
    void theRuleNeedsAProfileAndASquad() {
        assertThatNullPointerException().isThrownBy(() -> RosterLimitRule.of(null));
        assertThatNullPointerException().isThrownBy(() -> rule.isAtMaximum(null));
        assertThatNullPointerException().isThrownBy(() -> rule.placesLeft(null));
        assertThatNullPointerException().isThrownBy(() -> rule.exitRefusal(null, List.of()));
    }

    private static String nameOf(Squad squad, Role role, int number) {
        return RosterSquads.player(squad, role, number).name();
    }
}
