package org.tasktelemetry.matchsimulator.engine.agents.shot;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.config.ShotConfig;

class ShotOutcomeDrawerTest {

    private final ShotOutcomeDrawer drawer = new ShotOutcomeDrawer(ShotConfig.defaults(), new MatchRandom(1));

    @ParameterizedTest
    @CsvSource({
            "0.19, true",
            "0.20, false",
            "0.90, false"
    })
    void itIsAGoalOnlyWhenTheDrawFallsUnderTheProbability(double draw, boolean goal) {
        ShotOutcomeDrawer.Result result = drawer.resultOf(0.20, draw, 0.99);

        assertThat(result == ShotOutcomeDrawer.Result.GOAL).isEqualTo(goal);
    }
}
