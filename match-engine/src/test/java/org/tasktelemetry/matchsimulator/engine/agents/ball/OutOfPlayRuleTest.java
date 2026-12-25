package org.tasktelemetry.matchsimulator.engine.agents.ball;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.RestartConfig;

class OutOfPlayRuleTest {

    private static final double ROUNDING = 0.000001;

    private final OutOfPlayRule rule = new OutOfPlayRule(new PitchGeometry(105, 68),
            RestartConfig.defaults().spots());

    @ParameterizedTest(name = "out at {0},{1} off {2}")
    @CsvSource({
            "-0.1, 20, HOME, CORNER, AWAY",
            "-0.1, 20, AWAY, GOAL_KICK, HOME",
            "105.1, 50, AWAY, CORNER, HOME",
            "105.1, 50, HOME, GOAL_KICK, AWAY",
            "40, -0.1, HOME, THROW_IN, AWAY",
            "40, 68.1, AWAY, THROW_IN, HOME"
    })
    void theLineAndTheLastTouchDecideTheRestart(double x, double y, MatchSide lastTouch,
            OutOfPlayRule.RestartKind kind, MatchSide restarting) {
        OutOfPlayRule.Restart restart = rule.restartFor(x, y, lastTouch).orElseThrow();

        assertThat(restart.kind()).isEqualTo(kind);
        assertThat(restart.side()).isEqualTo(restarting);
    }

    @ParameterizedTest(name = "out at {0},{1} off {2}: taken from {3},{4}")
    @CsvSource({
            "-0.1, 20, AWAY, 5.5, 24.84",
            "-0.1, 50, AWAY, 5.5, 43.16",
            "-0.1, 34, AWAY, 5.5, 43.16",
            "105.1, 20, HOME, 99.5, 24.84",
            "105.1, 34, HOME, 99.5, 24.84"
    })
    void aGoalKickIsTakenAtTheCornerOfTheGoalAreaOnTheSideTheBallLeftFrom(double x, double y, MatchSide lastTouch,
            double spotX, double spotY) {
        OutOfPlayRule.Restart goalKick = rule.restartFor(x, y, lastTouch).orElseThrow();

        assertThat(goalKick.x()).isCloseTo(spotX, within(ROUNDING));
        assertThat(goalKick.y()).isCloseTo(spotY, within(ROUNDING));
    }

    @Test
    void aBallOnThePitchIsStillInPlay() {
        assertThat(rule.restartFor(105, 68, MatchSide.HOME)).isEmpty();
    }
}
