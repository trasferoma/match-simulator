package org.tasktelemetry.matchsimulator.engine.agents.ability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.Map;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.resolution.OutOfPositionPenalty;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class EffectiveAbilitiesTest {

    private final OutOfPositionPenalty outOfPosition = new OutOfPositionPenalty(0.9);

    @ParameterizedTest(name = "strength {0}, venue {1}, out of position {2}")
    @CsvSource({
            "1.0, 1.0, false, 0.60",
            "1.1, 1.0, false, 0.66",
            "1.0, 1.05, false, 0.63",
            "1.0, 1.0, true, 0.54"
    })
    void eachModifierScalesTheSkillsAndNeutralOnesLeaveThem(double strength, double venue, boolean moved,
            double expected) {
        Team team = TestTeams.uniformTeam("team", 60);
        Player midfielder = team.starters().get(5);
        Map<Player, Role> sectors = moved ? Map.of(midfielder, Role.DEFENDER) : Map.of();
        Team fielded = new Team(team.name(), team.style(), team.starters(), team.bench(), sectors, strength);

        EffectiveAbilities effective = EffectiveAbilities.of(midfielder, TeamOnPitch.startingWith(fielded), venue,
                outOfPosition);

        assertThat(effective.passing()).isCloseTo(expected, within(1e-9));
        assertThat(effective.tackling()).isCloseTo(expected, within(1e-9));
        assertThat(effective.paceRating()).isEqualTo(60);
    }
}
