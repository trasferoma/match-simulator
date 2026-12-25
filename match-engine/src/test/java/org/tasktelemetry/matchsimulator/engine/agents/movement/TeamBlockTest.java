package org.tasktelemetry.matchsimulator.engine.agents.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.DoubleSummaryStatistics;
import java.util.function.ToDoubleFunction;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.TestPlans;
import org.tasktelemetry.matchsimulator.engine.config.agents.BlockConfig;

class TeamBlockTest {

    private static final double ROUNDING = 0.000001;
    private static final int STEPS = 100;

    private final BlockConfig config = TestAgents.CONFIG.block();
    private final PitchAgents agents = new PitchAgents();
    private final TeamBlock block = new TeamBlock(MatchSide.HOME, TestAgents.GEOMETRY, config,
            TestAgents.CONFIG.stepSeconds(), TestPlans.balanced());

    @ParameterizedTest
    @CsvSource({
        "HOME, 2, 34", "HOME, 103, 34", "HOME, 50, 0", "HOME, 50, 68", "HOME, 2, 0", "HOME, 103, 68",
        "AWAY, 2, 34", "AWAY, 103, 34", "AWAY, 50, 0", "AWAY, 50, 68", "AWAY, 2, 0", "AWAY, 103, 68"
    })
    void theBlockNeverGetsShorterOrNarrowerThanItsMinimum(MatchSide possession, double ballX, double ballY) {
        TestAgents.addOutfield(agents, MatchSide.HOME, 4, 4, 2);
        new FormationSpots(config).assign(agents, MatchSide.HOME);
        block.follow(TestAgents.GEOMETRY.centreX(), TestAgents.GEOMETRY.centreY(), 0, 0, possession.opposite());

        for (int step = 0; step < STEPS; step++) {
            block.follow(ballX, ballY, 0, 0, possession);
            block.place(agents, TestAgents.GEOMETRY.centreX());

            assertThat(spreadOf(PitchAgents.Agent::targetX))
                    .isGreaterThanOrEqualTo(config.size().minimumLength() - ROUNDING);
            assertThat(spreadOf(PitchAgents.Agent::targetY))
                    .isGreaterThanOrEqualTo(config.size().minimumWidth() - ROUNDING);
        }
    }

    @Test
    void afterARestartTheLineHoldsWhereTheMenAreUntilTheBallIsLost() {
        TestAgents.addOutfield(agents, MatchSide.HOME, 4, 4, 2);
        new FormationSpots(config).assign(agents, MatchSide.HOME);
        block.follow(2, 34, 0, 0, MatchSide.AWAY);
        agents.all().forEach(agent -> agent.placeAt(22, agent.y()));
        block.resumeFrom(agents, MatchSide.HOME);

        for (int step = 0; step < STEPS; step++) {
            block.follow(30, 34, 0, 0, MatchSide.HOME);
        }
        block.place(agents, TestAgents.GEOMETRY.length());
        double held = rearTarget();
        block.follow(30, 34, 0, 0, MatchSide.AWAY);
        block.place(agents, TestAgents.GEOMETRY.length());

        double oneStep = config.flow().depthSpeed() * TestAgents.CONFIG.stepSeconds();
        assertThat(held).isCloseTo(22, within(ROUNDING));
        assertThat(rearTarget()).isCloseTo(22 - oneStep, within(ROUNDING));
    }

    @Test
    void theLineHeldAfterARestartNeverStandsHigherThanItDoesInLivePlay() {
        TestAgents.addOutfield(agents, MatchSide.HOME, 4, 4, 2);
        new FormationSpots(config).assign(agents, MatchSide.HOME);
        block.follow(2, 34, 0, 0, MatchSide.AWAY);
        agents.all().forEach(agent -> agent.placeAt(84, agent.y()));
        block.resumeFrom(agents, MatchSide.HOME);

        for (int step = 0; step < STEPS; step++) {
            block.follow(30, 34, 0, 0, MatchSide.HOME);
        }
        block.place(agents, TestAgents.GEOMETRY.length());

        assertThat(rearTarget()).isCloseTo(config.line().attackingMaximum(), within(ROUNDING));
    }

    @ParameterizedTest(name = "{0}-{1}-{2} defends with its line at {3} m")
    @CsvSource({
        "4, 4, 2, 46",
        "2, 3, 5, 34.75",
        "5, 4, 1, 50.5"
    })
    void theLineIsAnchoredToTheCentreOfTheTeam(int defenders, int midfielders, int forwards, double expectedRear) {
        TestAgents.addOutfield(agents, MatchSide.HOME, defenders, midfielders, forwards);
        new FormationSpots(config).assign(agents, MatchSide.HOME);
        block.follow(80, 34, 0, 0, MatchSide.AWAY);

        block.place(agents, TestAgents.GEOMETRY.length());

        assertThat(rearTarget()).isCloseTo(expectedRear, within(ROUNDING));
    }

    @Test
    void afterARestartTheMenForwardAreNotCountedTwiceAgainstTheLine() {
        TestAgents.addOutfield(agents, MatchSide.HOME, 2, 3, 5);
        new FormationSpots(config).assign(agents, MatchSide.HOME);
        block.follow(2, 34, 0, 0, MatchSide.AWAY);
        agents.all().forEach(agent -> agent.placeAt(22, agent.y()));
        block.resumeFrom(agents, MatchSide.HOME);

        block.follow(30, 34, 0, 0, MatchSide.HOME);
        block.place(agents, TestAgents.GEOMETRY.length());

        double oneStepOfStretching = 0.2;
        assertThat(rearTarget()).isCloseTo(22, within(oneStepOfStretching));
    }

    private double rearTarget() {
        return agents.all().stream()
                .mapToDouble(PitchAgents.Agent::targetX)
                .min()
                .orElseThrow();
    }

    private double spreadOf(ToDoubleFunction<PitchAgents.Agent> coordinate) {
        DoubleSummaryStatistics statistics = agents.all().stream()
                .mapToDouble(coordinate)
                .summaryStatistics();
        return statistics.getMax() - statistics.getMin();
    }
}
