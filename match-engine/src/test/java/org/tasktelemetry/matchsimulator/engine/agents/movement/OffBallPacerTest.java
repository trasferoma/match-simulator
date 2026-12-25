package org.tasktelemetry.matchsimulator.engine.agents.movement;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.TestPlans;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class OffBallPacerTest {

    private static final double PACE = 5;

    @Test
    void onlyACautiousSideAwayFromTheBallTakesItEasy() {
        SidePlans plans = TestPlans.balanced();
        plans.field(MatchSide.HOME, plans.teamOf(MatchSide.HOME).withStyle(PlayStyle.PRECAUTION));
        PitchAgents agents = new PitchAgents();
        PitchAgents.Agent farAway = running(agents, MatchSide.HOME, 20);
        PitchAgents.Agent nearTheBall = running(agents, MatchSide.HOME, 55);
        PitchAgents.Agent onTheBall = running(agents, MatchSide.HOME, 20);
        onTheBall.actOnBall();
        PitchAgents.Agent balanced = running(agents, MatchSide.AWAY, 20);

        new OffBallPacer(TestAgents.CONFIG.movement(), plans).apply(agents, 60, 34);

        assertThat(farAway.targetSpeed()).isLessThan(PACE);
        assertThat(nearTheBall.targetSpeed()).isEqualTo(PACE);
        assertThat(onTheBall.targetSpeed()).isEqualTo(PACE);
        assertThat(balanced.targetSpeed()).isEqualTo(PACE);
    }

    private static PitchAgents.Agent running(PitchAgents agents, MatchSide side, double x) {
        PitchAgents.Agent agent = TestAgents.add(agents, side, Role.MIDFIELDER, x, 34);
        agent.headTo(x + 10, 34, PACE);
        return agent;
    }
}
