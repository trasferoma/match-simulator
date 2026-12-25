package org.tasktelemetry.matchsimulator.engine.agents.ball;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class OffsideLineTest {

    private final PitchAgents agents = new PitchAgents();
    private final OffsideLine line = new OffsideLine(new PitchGeometry(105, 68));

    @Test
    void onlyTheTeammatesBeyondTheSecondLastOpponentAreOffside() {
        add(MatchSide.AWAY, Role.GOALKEEPER, 102);
        add(MatchSide.AWAY, Role.DEFENDER, 80);
        PitchAgents.Agent passer = add(MatchSide.HOME, Role.MIDFIELDER, 60);
        add(MatchSide.HOME, Role.FORWARD, 79);
        PitchAgents.Agent beyond = add(MatchSide.HOME, Role.FORWARD, 85);

        assertThat(line.beyondTheLine(agents, passer)).containsExactly(beyond);
    }

    @Test
    void nobodyIsOffsideInHisOwnHalfOrLevelWithTheBall() {
        add(MatchSide.AWAY, Role.GOALKEEPER, 40);
        add(MatchSide.AWAY, Role.DEFENDER, 30);
        PitchAgents.Agent passer = add(MatchSide.HOME, Role.MIDFIELDER, 50);
        add(MatchSide.HOME, Role.FORWARD, 50);
        add(MatchSide.HOME, Role.FORWARD, 45);

        assertThat(line.beyondTheLine(agents, passer)).isEmpty();
    }

    private PitchAgents.Agent add(MatchSide side, Role role, double x) {
        Player player = TestTeams.player("p" + agents.all().size(), role, TestTeams.uniform(60));
        return agents.add(player, side, role, x, 34);
    }
}
