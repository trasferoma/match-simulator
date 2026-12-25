package org.tasktelemetry.matchsimulator.engine.agents.pitch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class PitchAgentsTest {

    private static final int AVERAGE_RATING = 65;

    private final PitchAgents agents = new PitchAgents();

    @Test
    void afterASubstitutionAndADismissalEachSideListsItsMenInPitchOrder() {
        PitchAgents.Agent replaced = add("first", MatchSide.HOME);
        PitchAgents.Agent opponent = add("opponent", MatchSide.AWAY);
        PitchAgents.Agent dismissed = add("second", MatchSide.HOME);
        PitchAgents.Agent stayer = add("third", MatchSide.HOME);
        Player substitute = player("substitute");

        PitchAgents.Agent entrant = agents.replace(replaced, substitute, Role.MIDFIELDER);
        agents.remove(dismissed);

        assertThat(agents.all()).containsExactly(entrant, opponent, stayer);
        assertThat(agents.onSide(MatchSide.HOME)).containsExactly(entrant, stayer);
        assertThat(agents.onSide(MatchSide.AWAY)).containsExactly(opponent);
    }

    private PitchAgents.Agent add(String name, MatchSide side) {
        Player player = player(name);
        return agents.add(player, side, Role.MIDFIELDER, 0, 0);
    }

    private Player player(String name) {
        PlayerAttributes attributes = TestTeams.uniform(AVERAGE_RATING);
        return TestTeams.player(name, Role.MIDFIELDER, attributes);
    }
}
