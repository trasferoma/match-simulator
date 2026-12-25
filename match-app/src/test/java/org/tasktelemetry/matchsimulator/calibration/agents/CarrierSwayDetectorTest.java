package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;

class CarrierSwayDetectorTest {

    private static final double LOOP_FRAMES = 15;
    private static final Path FIGURE_EIGHT = CarrierSwayDetectorTest::onAFigureOfEight;
    private static final Path STRAIGHT = index -> new double[] {50 + 0.6 * index, 34};

    private interface Path {

        double[] at(int index);
    }

    static Stream<Arguments> stretches() {
        Arguments figureOfEight = Arguments.of("figure of eight", FIGURE_EIGHT, 16, false, 1);
        Arguments straightRun = Arguments.of("straight run", STRAIGHT, 16, false, 0);
        Arguments oneSecond = Arguments.of("figure of eight lasting one second", FIGURE_EIGHT, 7, false, 0);
        Arguments cornerTaker = Arguments.of("corner taker", FIGURE_EIGHT, 16, true, 0);
        return Stream.of(figureOfEight, straightRun, oneSecond, cornerTaker);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stretches")
    void onlyALongTwistingRunUnderPressureIsASway(String scene, Path path, int frames, boolean stopped, int sways) {
        CarrierSwayDetector detector = new CarrierSwayDetector();
        for (int index = 0; index < frames; index++) {
            double[] spot = path.at(index);
            PlayerSpot carrier = MotionFrames.outfield("carrier", MatchSide.HOME, spot[0], spot[1]);
            PlayerSpot defender = MotionFrames.outfield("defender", MatchSide.AWAY, spot[0] + 5, spot[1]);
            MotionFrames.feedCarried(detector, index, stopped, carrier, defender);
        }

        int found = detector.finish().sways();

        assertThat(found).isEqualTo(sways);
    }

    private static double[] onAFigureOfEight(int index) {
        double angle = 2 * Math.PI * index / LOOP_FRAMES;
        double twiceAngle = 2 * angle;
        double along = 50 + 3 * Math.sin(angle);
        double across = 34 + 1.5 * Math.sin(twiceAngle);
        return new double[] {along, across};
    }
}
