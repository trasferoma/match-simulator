package org.tasktelemetry.matchsimulator.engine.team;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.tasktelemetry.matchsimulator.engine.team.TeamFixtures.lineup;
import static org.tasktelemetry.matchsimulator.engine.team.TeamFixtures.player;
import static org.tasktelemetry.matchsimulator.engine.team.TeamFixtures.standardBench;
import static org.tasktelemetry.matchsimulator.engine.team.TeamFixtures.standardStarters;
import static org.tasktelemetry.matchsimulator.engine.team.TeamFixtures.teamWithStarters;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TeamRuleViolationTest {

    @Test
    void aWrongNumberOfStartersNamesTheRuleWithExpectedAndFoundCounts() {
        List<Player> tenStarters = lineup("H", 1, 4, 3, 2);

        assertViolation(() -> teamWithStarters(tenStarters), TeamRule.STARTERS_COUNT, 11, 10);
    }

    @Test
    void twoGoalkeepersNameTheRuleWithTheFoundCount() {
        List<Player> twoGoalkeepers = lineup("H", 2, 3, 4, 2);

        assertViolation(() -> teamWithStarters(twoGoalkeepers), TeamRule.ONE_GOALKEEPER, 2L);
    }

    @Test
    void aMissingDepartmentNamesTheRuleWithTheMissingRole() {
        List<Player> noDefenders = lineup("H", 1, 0, 5, 5);

        assertViolation(() -> teamWithStarters(noDefenders), TeamRule.ROLE_MISSING, Role.DEFENDER);
    }

    @Test
    void aRepeatedPlayerNameNamesTheRuleWithTheName() {
        List<Player> starters = standardStarters();
        List<Player> bench = new ArrayList<>(standardBench());
        Player repeated = player(starters.get(0).name(), Role.FORWARD);
        bench.set(0, repeated);

        assertViolation(() -> new Team("Home", PlayStyle.BALANCED, starters, bench), TeamRule.PLAYER_NAME_REPEATED,
                repeated.name());
    }

    @Test
    void aBlankTeamNameNamesTheRule() {
        List<Player> starters = standardStarters();

        assertViolation(() -> new Team(" ", PlayStyle.BALANCED, starters, List.of()), TeamRule.TEAM_NAME_BLANK);
    }

    @Test
    void aBlankPlayerNameNamesTheRule() {
        assertViolation(() -> player(" ", Role.DEFENDER), TeamRule.PLAYER_NAME_BLANK);
    }

    @Test
    void anAttributeOutOfScaleNamesTheRuleWithAttributeBoundsAndValue() {
        assertViolation(() -> new PlayerAttributes(50, 50, 50, 50, 50, 101, 50, 50, 50),
                TeamRule.ATTRIBUTE_OUT_OF_SCALE, "pace", PlayerAttributes.MIN_VALUE, PlayerAttributes.MAX_VALUE, 101);
    }

    @Test
    void anAgeOutOfRangeNamesTheRuleWithBoundsAndValue() {
        PlayerAttributes attributes = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
        int tooOld = Player.MAX_AGE + 1;

        assertViolation(() -> new Player("Marco Rossi", Role.DEFENDER, tooOld, attributes),
                TeamRule.PLAYER_AGE_OUT_OF_RANGE, Player.MIN_AGE, Player.MAX_AGE, tooOld);
    }

    @Test
    void aStartingSectorForANonStarterNamesTheRuleWithTheName() {
        Player benchPlayer = standardBench().get(1);
        Map<Player, Role> sectors = Map.of(benchPlayer, Role.FORWARD);

        assertViolation(() -> new Team("Home", PlayStyle.BALANCED, standardStarters(), standardBench(), sectors),
                TeamRule.STARTING_SECTOR_NOT_A_STARTER, benchPlayer.name());
    }

    @Test
    void aStartingSectorEqualToTheRoleNamesTheRuleWithTheName() {
        List<Player> starters = standardStarters();
        Player defender = starters.get(1);
        Map<Player, Role> sectors = Map.of(defender, Role.DEFENDER);

        assertViolation(() -> new Team("Home", PlayStyle.BALANCED, starters, List.of(), sectors),
                TeamRule.STARTING_SECTOR_REDUNDANT, defender.name());
    }

    @Test
    void twoGoalkeepersBySectorNameTheRuleWithTheFoundCount() {
        List<Player> starters = standardStarters();
        Map<Player, Role> sectors = Map.of(starters.get(1), Role.GOALKEEPER);

        assertViolation(() -> new Team("Home", PlayStyle.BALANCED, starters, List.of(), sectors),
                TeamRule.ONE_GOALKEEPER, 2L);
    }

    private void assertViolation(Runnable action, TeamRule rule, Object... arguments) {
        assertThatThrownBy(action::run)
                .isInstanceOf(IllegalArgumentException.class)
                .isInstanceOfSatisfying(TeamRuleViolation.class, violation -> {
                    assertThat(violation.rule()).isEqualTo(rule);
                    assertThat(violation.arguments()).containsExactly(arguments);
                });
    }
}
