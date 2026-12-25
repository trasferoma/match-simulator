package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;

class CarrierWaitDetectorTest {

    @ParameterizedTest(name = "{0} frames, opponent at {1} m, stopped {2}")
    @CsvSource({
            "13, 2, false, 1",
            "8, 2, false, 0",
            "13, 6, false, 0",
            "13, 2, true, 0"})
    void onlyALongStandUnderPressureInPlayIsAnOverlongWait(int frames, double distance, boolean stopped, int waits) {
        CarrierWaitDetector detector = new CarrierWaitDetector();
        PlayerSpot carrier = MotionFrames.outfield("carrier", MatchSide.HOME, 50, 34);
        PlayerSpot opponent = MotionFrames.outfield("opponent", MatchSide.AWAY, 50 + distance, 34);
        for (int index = 0; index < frames; index++) {
            MotionFrames.feedCarried(detector, index, stopped, carrier, opponent);
        }

        int found = detector.tally().overlongWaits();

        assertThat(found).isEqualTo(waits);
    }
}
