package org.tasktelemetry.matchsimulator.engine.agents.movement;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

final class TestAgents {

    static final AgentEngineConfig CONFIG = AgentEngineConfig.defaults();
    static final PitchGeometry GEOMETRY = new PitchGeometry(CONFIG.pitchLength(), CONFIG.pitchWidth());

    private static final int AVERAGE_RATING = 65;

    private TestAgents() {
    }

    static PitchAgents.Agent add(PitchAgents agents, MatchSide side, Role role, double x, double y) {
        return addRated(agents, side, role, AVERAGE_RATING, x, y);
    }

    static PitchAgents.Agent addRated(PitchAgents agents, MatchSide side, Role role, int rating, double x,
            double y) {
        String name = side + "-" + role + "-" + agents.all().size();
        PlayerAttributes attributes = TestTeams.uniform(rating);
        Player player = TestTeams.player(name, role, attributes);
        return agents.add(player, side, role, x, y);
    }

    static void addOutfield(PitchAgents agents, MatchSide side, int defenders, int midfielders, int forwards) {
        addLine(agents, side, Role.DEFENDER, defenders);
        addLine(agents, side, Role.MIDFIELDER, midfielders);
        addLine(agents, side, Role.FORWARD, forwards);
    }

    private static void addLine(PitchAgents agents, MatchSide side, Role role, int men) {
        for (int man = 0; man < men; man++) {
            add(agents, side, role, GEOMETRY.centreX(), GEOMETRY.centreY());
        }
    }
}
