package org.tasktelemetry.matchsimulator.engine.agents.shot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import org.tasktelemetry.matchsimulator.engine.config.agents.ChanceConfig;
import org.tasktelemetry.matchsimulator.engine.event.ShotKind;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;

class ChanceModelTest {

    private final ChanceConfig config = ChanceConfig.defaults();
    private final ChanceModel model = new ChanceModel(config.model(), config.shooting().goalHalfWidth());

    static Stream<Arguments> betterAndWorseChances() {
        return Stream.of(
                arguments("closer", shot(8, 0, 0, false), shot(18, 0, 0, false)),
                arguments("more central", shot(10, 0, 0, false), shot(10, 12, 0, false)),
                arguments("not pressed", shot(10, 0, 0, false), shot(10, 0, 0, true)),
                arguments("nobody in the way", shot(10, 0, 0, false), shot(10, 0, 2, false)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("betterAndWorseChances")
    void theBetterSituationIsWorthMore(String name, ChanceModel.Situation better, ChanceModel.Situation worse) {
        assertThat(model.expectedGoals(better)).isGreaterThan(model.expectedGoals(worse));
    }

    private static ChanceModel.Situation shot(double depth, double offCentre, int bodies, boolean pressed) {
        return new ChanceModel.Situation(depth, offCentre, ShotKind.FOOT, PlayPhase.BUILD_UP, bodies, pressed, 0.7);
    }
}
