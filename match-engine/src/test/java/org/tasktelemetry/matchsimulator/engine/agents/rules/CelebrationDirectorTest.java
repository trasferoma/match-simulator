package org.tasktelemetry.matchsimulator.engine.agents.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.CelebrationStyle;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.ChoreographyPicker;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.ChoreographyStage;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class CelebrationDirectorTest {

    private final AgentEngineConfig config = AgentEngineConfig.defaults();
    private final PitchGeometry geometry = new PitchGeometry(105, 68);
    private final PitchAgents agents = new PitchAgents();

    @Test
    void aScorerWhoHasLeftThePitchSendsNobodyToCelebrate() {
        PitchAgents.Agent scorer = add("scorer", 90, 20);
        PitchAgents.Agent mate = add("mate", 85, 25);
        CelebrationDirector celebrations = director();
        celebrations.start(agents, scorer, Score.goalless());
        agents.remove(scorer);

        celebrations.direct();

        assertThat(mate.targetX()).isEqualTo(85);
        assertThat(mate.targetY()).isEqualTo(25);
    }

    @ParameterizedTest
    @CsvSource({"4, 4", "6, 5"})
    void atMostFiveOutfieldMatesWhoCanArriveInTimeGatherAroundTheScorer(int matesNearTheFlag, int joining) {
        PitchAgents.Agent scorer = add("scorer", 90, 20);
        PitchAgents.Agent keeper = add("keeper", Role.GOALKEEPER, 99, 6);
        PitchAgents.Agent farAway = add("far away", 10, 60);
        for (int index = 0; index < matesNearTheFlag; index++) {
            add("mate " + index, 95 - index, 10);
        }
        CelebrationDirector celebrations = director();

        celebrations.start(agents, scorer, Score.goalless());
        celebrations.direct();

        assertThat(celebrations.isCelebrating(keeper)).isFalse();
        assertThat(celebrations.isCelebrating(farAway)).isFalse();
        assertThat(agents.all())
                .filteredOn(agent -> agent != scorer && celebrations.isCelebrating(agent))
                .hasSize(joining)
                .allSatisfy(mate -> assertThat(
                        PitchGeometry.distance(mate.targetX(), mate.targetY(), scorer.targetX(), scorer.targetY()))
                        .isCloseTo(config.restart().celebration().huddleRadius(), within(1e-9)));
    }

    private CelebrationDirector director() {
        PlayerMotion motion = new PlayerMotion(config.movement(), geometry, config.stepSeconds());
        ChoreographyPicker cornerFlag = (scorer, score) -> CelebrationStyle.CORNER_FLAG.choreographyOn(
                new ChoreographyStage(geometry, config.restart().celebration(), config.stepSeconds(), scorer));
        return new CelebrationDirector(cornerFlag, config.restart(), motion, config.stepSeconds());
    }

    private PitchAgents.Agent add(String name, double x, double y) {
        return add(name, Role.FORWARD, x, y);
    }

    private PitchAgents.Agent add(String name, Role role, double x, double y) {
        PlayerAttributes attributes = TestTeams.uniform(65);
        Player player = TestTeams.player(name, role, attributes);
        return agents.add(player, MatchSide.HOME, role, x, y);
    }
}
