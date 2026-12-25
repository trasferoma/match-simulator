package org.tasktelemetry.matchsimulator.engine.agents.movement;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;

class FormationSpotsTest {

    private final PitchAgents agents = new PitchAgents();
    private final FormationSpots spots = new FormationSpots(TestAgents.CONFIG.block());

    @ParameterizedTest
    @CsvSource({
        "4, 4, 2", "4, 3, 3", "3, 5, 2", "5, 3, 2", "4, 5, 1", "3, 4, 3", "5, 4, 1",
        "4, 4, 1", "3, 4, 2", "4, 4, 0", "5, 0, 4", "1, 1, 1", "8, 1, 1"
    })
    void everyManGetsHisOwnSpot(int defenders, int midfielders, int forwards) {
        TestAgents.addOutfield(agents, MatchSide.HOME, defenders, midfielders, forwards);

        spots.assign(agents, MatchSide.HOME);

        List<String> taken = agents.all().stream()
                .map(agent -> agent.depthShare() + "/" + agent.widthShare())
                .toList();
        assertThat(taken).doesNotHaveDuplicates();
    }
}
