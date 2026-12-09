package org.tasktelemetry.matchsimulator.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.resolution.OutOfPositionPenalty;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class StartingSectorsTest {

    private static final double PENALTY_MULTIPLIER = 0.5;
    private static final double NEUTRAL = 1.0;

    private final List<Player> starters = starters();
    private final Player defenderInMidfield = starters.get(1);
    private final Player naturalDefender = starters.get(2);
    private final OutOfPositionPenalty penalty = new OutOfPositionPenalty(PENALTY_MULTIPLIER);

    @Test
    void aStarterWithAnotherStartingSectorStartsOutOfPosition() {
        TeamOnPitch start = TeamOnPitch.startingWith(teamWithADefenderInMidfield());

        assertThat(start.isOutOfPosition(defenderInMidfield)).isTrue();
        assertThat(start.isOutOfPosition(naturalDefender)).isFalse();
    }

    @Test
    void theOutOfPositionFactorAppliesFromTheKickOff() {
        TeamOnPitch start = TeamOnPitch.startingWith(teamWithADefenderInMidfield());

        assertThat(penalty.factorOf(start, defenderInMidfield)).isEqualTo(PENALTY_MULTIPLIER);
        assertThat(penalty.factorOf(start, naturalDefender)).isEqualTo(NEUTRAL);
    }

    @Test
    void theDeploymentCountsTheStartingSectors() {
        TeamOnPitch start = TeamOnPitch.startingWith(teamWithADefenderInMidfield());

        assertThat(Deployment.of(start)).isEqualTo(new Deployment(3, 5, 2));
    }

    @Test
    void theRoleOfAStarterIsItsStartingSector() {
        TeamOnPitch start = TeamOnPitch.startingWith(teamWithADefenderInMidfield());

        assertThat(start.roleOf(defenderInMidfield)).isEqualTo(Role.MIDFIELDER);
        assertThat(start.roleOf(naturalDefender)).isEqualTo(Role.DEFENDER);
    }

    @Test
    void withoutStartingSectorsEveryoneStartsInTheNaturalRole() {
        Team team = new Team("Home", PlayStyle.BALANCED, starters, List.of());
        TeamOnPitch start = TeamOnPitch.startingWith(team);

        assertThat(starters).noneMatch(start::isOutOfPosition);
        assertThat(Deployment.of(start)).isEqualTo(new Deployment(4, 4, 2));
        assertThat(team.startingSectors()).isEmpty();
    }

    private Team teamWithADefenderInMidfield() {
        Map<Player, Role> sectors = new LinkedHashMap<>();
        sectors.put(defenderInMidfield, Role.MIDFIELDER);
        return new Team("Home", PlayStyle.BALANCED, starters, List.of(), sectors);
    }

    private static List<Player> starters() {
        List<Player> players = new ArrayList<>();
        players.add(player("GK", Role.GOALKEEPER));
        for (int number = 1; number <= 4; number++) {
            players.add(player("D" + number, Role.DEFENDER));
        }
        for (int number = 1; number <= 4; number++) {
            players.add(player("M" + number, Role.MIDFIELDER));
        }
        for (int number = 1; number <= 2; number++) {
            players.add(player("F" + number, Role.FORWARD));
        }
        return players;
    }

    private static Player player(String name, Role role) {
        PlayerAttributes attributes = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }
}
