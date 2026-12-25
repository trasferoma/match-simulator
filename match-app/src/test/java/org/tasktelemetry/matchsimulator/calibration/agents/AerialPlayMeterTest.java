package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.calibration.BenchEvents;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;

class AerialPlayMeterTest {

    private final AerialPlayMeter meter = new AerialPlayMeter();

    @Test
    void oneFlightOverTheHeadsAndOneClearedOpenPlayCrossCountOnceEach() {
        double[] heights = {0, 1, 3, 5, 3, 1};
        for (int index = 0; index < heights.length; index++) {
            MotionFrames.feedBallAtHeight(meter, index, heights[index]);
        }
        MatchEvent cross = BenchEvents.event(EventType.CROSS_COMPLETED, MatchSide.HOME, PlayPhase.BUILD_UP);
        MatchEvent clearance = BenchEvents.event(EventType.CLEARANCE, MatchSide.HOME, PlayPhase.BUILD_UP);
        MatchEvent corner = BenchEvents.event(EventType.CROSS_FAILED, MatchSide.HOME, PlayPhase.SET_PIECE);

        List<MatchEvent> events = List.of(cross, clearance, corner);

        AerialPlayMeter.Tally tally = meter.tally(events);

        AerialPlayMeter.Tally expected = new AerialPlayMeter.Tally(1, 1, 1);
        assertThat(tally).isEqualTo(expected);
    }
}
