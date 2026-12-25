package org.tasktelemetry.matchsimulator.engine.agents.movement;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class PlayerMotionTest {

    private static final double FLAT_OUT = 20;
    private static final double ROUNDING = 0.000001;

    private final PitchAgents agents = new PitchAgents();
    private final PlayerMotion motion = new PlayerMotion(TestAgents.CONFIG.movement(), TestAgents.GEOMETRY,
            TestAgents.CONFIG.stepSeconds());

    @Test
    void aFastPlayerLeavesASlowOneThreeMetresBehindOverThirtyMetres() {
        PitchAgents.Agent fast = runner(90, 100);
        PitchAgents.Agent slow = runner(65, 100);

        while (fast.x() < 30) {
            motion.advance(fast);
            motion.advance(slow);
        }

        assertThat(fast.x() - slow.x()).isGreaterThanOrEqualTo(3);
    }

    @ParameterizedTest
    @CsvSource({"1, 0.3", "1, 40", "65, 3", "100, 0.3", "100, 3", "100, 40"})
    void aPlayerReachesHisTargetWithoutOvershootingIt(int pace, double metres) {
        PitchAgents.Agent agent = runner(pace, metres);
        double previous = 0;

        for (int step = 0; step < 200; step++) {
            motion.advance(agent);

            assertThat(agent.x()).isBetween(previous - ROUNDING, metres + ROUNDING);
            previous = agent.x();
        }

        assertThat(agent.x()).isGreaterThan(metres - 0.01);
    }

    private PitchAgents.Agent runner(int pace, double metres) {
        PitchAgents.Agent agent = TestAgents.addRated(agents, MatchSide.HOME, Role.FORWARD, pace, 0, 34);
        agent.headTo(metres, 34, FLAT_OUT);
        return agent;
    }
}
