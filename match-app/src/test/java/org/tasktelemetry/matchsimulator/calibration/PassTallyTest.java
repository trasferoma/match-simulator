package org.tasktelemetry.matchsimulator.calibration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;

class PassTallyTest {

    @Test
    void passesOutOfPlayAreAttemptsThatDidNotArrive() {
        List<MatchEvent> events = new ArrayList<>();
        List<MatchEvent> completed = BenchEvents.repeated(60, EventType.PASS_COMPLETED, MatchSide.HOME);
        List<MatchEvent> intercepted = BenchEvents.repeated(25, EventType.INTERCEPTION, MatchSide.HOME);
        List<MatchEvent> wide = BenchEvents.repeated(15, EventType.PASS_OUT_OF_PLAY, MatchSide.HOME);
        List<MatchEvent> opponents = BenchEvents.repeated(7, EventType.PASS_COMPLETED, MatchSide.AWAY);
        events.addAll(completed);
        events.addAll(intercepted);
        events.addAll(wide);
        events.addAll(opponents);

        PassTally tally = PassTally.of(events, MatchSide.HOME);

        PassTally expected = new PassTally(60, 100);
        assertThat(tally).isEqualTo(expected);
        assertThat(tally.completionShare()).isEqualTo(0.6);
    }

    @Test
    void aCrossThatArrivedAndWasClearedIsOneFailedAttempt() {
        List<MatchEvent> events = BenchEvents.inOpenPlay(MatchSide.HOME, EventType.CROSS_COMPLETED,
                EventType.CLEARANCE);

        PassTally tally = PassTally.of(events, MatchSide.HOME);

        PassTally expected = new PassTally(0, 1);
        assertThat(tally).isEqualTo(expected);
    }

    @Test
    void theOtherCrossesAndTheOffsideCountWhileDuelsAndShotsDoNot() {
        List<MatchEvent> events = BenchEvents.inOpenPlay(MatchSide.HOME, EventType.CROSS_FAILED,
                EventType.CROSS_DEFLECTED_TO_CORNER, EventType.OFFSIDE, EventType.TACKLE,
                EventType.DRIBBLE_COMPLETED, EventType.SHOT_SAVED);

        PassTally tally = PassTally.of(events, MatchSide.HOME);

        PassTally expected = new PassTally(0, 3);
        assertThat(tally).isEqualTo(expected);
    }
}
