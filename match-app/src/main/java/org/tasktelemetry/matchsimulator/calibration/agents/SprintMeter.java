package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.number;

import java.util.List;

import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Outcome;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

final class SprintMeter {

    private static final int FAST_PACE = 90;
    private static final int SLOW_PACE = 65;
    private static final int OTHER_ATTRIBUTES = 65;
    private static final double SPRINT_METRES = 30;
    private static final double TARGET_METRES = 100;
    private static final double FLAT_OUT = 20;
    private static final double MINIMUM_LEAD = 3;

    List<Row> measure() {
        AgentEngineConfig config = EngineChoice.agentConfig();
        PitchGeometry geometry = new PitchGeometry(config.pitchLength(), config.pitchWidth());
        PlayerMotion motion = new PlayerMotion(config.movement(), geometry, config.stepSeconds());
        PitchAgents agents = new PitchAgents();
        double lane = geometry.centreY();
        PitchAgents.Agent fast = runnerAt(agents, FAST_PACE, lane);
        PitchAgents.Agent slow = runnerAt(agents, SLOW_PACE, lane);
        double fastBefore = fast.x();
        double slowBefore = slow.x();
        while (fast.x() < SPRINT_METRES) {
            fastBefore = fast.x();
            slowBefore = slow.x();
            motion.advance(fast);
            motion.advance(slow);
        }
        double lastStepShare = (SPRINT_METRES - fastBefore) / (fast.x() - fastBefore);
        double slowAtTheLine = slowBefore + lastStepShare * (slow.x() - slowBefore);
        double lead = SPRINT_METRES - slowAtTheLine;
        String value = number(lead, 2) + " m";
        Outcome outcome = Outcome.of(lead >= MINIMUM_LEAD);
        Row row = new Row("12", "vantaggio di un 90 di velocità su un 65 in 30 m", ">= 3 m", value, outcome);
        return List.of(row);
    }

    private PitchAgents.Agent runnerAt(PitchAgents agents, int pace, double lane) {
        PlayerAttributes attributes = new PlayerAttributes(OTHER_ATTRIBUTES, OTHER_ATTRIBUTES, OTHER_ATTRIBUTES,
                OTHER_ATTRIBUTES, OTHER_ATTRIBUTES, pace, OTHER_ATTRIBUTES, OTHER_ATTRIBUTES, OTHER_ATTRIBUTES);
        Player player = new Player("runner " + pace, Role.FORWARD, Player.DEFAULT_AGE, attributes);
        PitchAgents.Agent agent = agents.add(player, MatchSide.HOME, Role.FORWARD, 0, lane);
        agent.headTo(TARGET_METRES, lane, FLAT_OUT);
        return agent;
    }
}
