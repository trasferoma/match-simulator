package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class NewGroupsPlanTest {

    private static PlannedTeam team(String name) {
        return new PlannedTeam(name, TeamTier.MEDIUM);
    }

    private static PlannedGroup group(String division, String... names) {
        List<PlannedTeam> teams = new ArrayList<>();
        for (String name : names) {
            teams.add(team(name));
        }
        return new PlannedGroup(division, teams);
    }

    @Test
    void groupsAndTeamsKeepTheirOrder() {
        NewGroupsPlan plan = new NewGroupsPlan(List.of(group("A", "T3", "T1"), group("B", "T2", "T4")));

        assertThat(plan.groups()).extracting(PlannedGroup::division).containsExactly("A", "B");
        assertThat(plan.groupOf("A").teams()).extracting(PlannedTeam::teamName).containsExactly("T3", "T1");
        assertThat(plan.groupOf("B").teams()).extracting(PlannedTeam::teamName).containsExactly("T2", "T4");
    }

    @Test
    void groupOfAnUnknownDivisionIsRejected() {
        NewGroupsPlan plan = new NewGroupsPlan(List.of(group("A", "T1")));

        assertThatThrownBy(() -> plan.groupOf("Z"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("no planned group for division Z");
    }

    @Test
    void listsAreCopiedAndNotModifiable() {
        List<PlannedTeam> teams = new ArrayList<>(List.of(team("T1")));
        List<PlannedGroup> groups = new ArrayList<>(List.of(new PlannedGroup("A", teams)));
        NewGroupsPlan plan = new NewGroupsPlan(groups);
        teams.add(team("T2"));
        groups.add(group("B", "T3"));

        assertThat(plan.groups()).hasSize(1);
        assertThat(plan.groupOf("A").teams()).hasSize(1);
        assertThatThrownBy(() -> plan.groups().add(group("B", "T3")))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> plan.groupOf("A").teams().add(team("T9")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void aGroupWithoutTeamsIsRejected() {
        assertThatThrownBy(() -> new PlannedGroup("A", List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("planned group A must have at least one team");
    }

    @Test
    void aTeamRepeatedInTheGroupIsRejected() {
        assertThatThrownBy(() -> group("A", "T1", "T2", "T1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a team appears once in planned group A, repeated: T1");
    }

    @Test
    void aTeamNameRepeatedBetweenGroupsIsRejected() {
        assertThatThrownBy(() -> new NewGroupsPlan(List.of(group("A", "T1", "T2"), group("B", "T3", "T2"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a team appears in one planned group, repeated: T2");
    }

    @Test
    void aDivisionRepeatedIsRejected() {
        assertThatThrownBy(() -> new NewGroupsPlan(List.of(group("A", "T1"), group("A", "T2"))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a division has one planned group, repeated: A");
    }

    @Test
    void aPlannedTeamKeepsItsTierAndNeedsAName() {
        assertThat(new PlannedTeam("T1", TeamTier.STRONG).tier()).isEqualTo(TeamTier.STRONG);
        assertThatThrownBy(() -> new PlannedTeam(" ", TeamTier.WEAK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("planned team name must not be blank");
    }

    @Test
    void aSeasonReviewMustMatchTheMovementWithTheDestination() {
        SeasonMovements none = new SeasonMovements(List.of());
        CupSummary notInCup = new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0);

        SeasonReview review = new SeasonReview("T1", "B", 2, MovementKind.PROMOTED, "A", notInCup, none);

        assertThat(review.destinationDivision()).isEqualTo("A");
        assertThatThrownBy(() -> new SeasonReview("T1", "B", 2, MovementKind.STAYED, "A", notInCup, none))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a STAYED user team keeps the division, found B to A");
        assertThatThrownBy(() -> new SeasonReview("T1", "B", 0, MovementKind.PROMOTED, "A", notInCup, none))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("review final position is numbered from 1, found 0");
    }

    @Test
    void anEliminatedCupSummaryNamesTheTurnAndTheSurvivors() {
        CupSummary eliminated = new CupSummary(CupResultKind.ELIMINATED, 3, 8);

        assertThat(eliminated.turn()).isEqualTo(3);
        assertThat(eliminated.survivorsAtStart()).isEqualTo(8);
        assertThatThrownBy(() -> new CupSummary(CupResultKind.ELIMINATED, 0, 8))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CupSummary(CupResultKind.WINNER, -1, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("cup summary turn must not be negative, found -1");
    }
}
