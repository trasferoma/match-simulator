package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.number;

import java.util.List;

import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Outcome;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.calibration.agents.FrameSequence.Interval;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.motion.MotionListener;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;

final class CarrierWaitDetector implements MotionListener {

    private static final String CRITERION = "11";
    private static final double OPPONENT_RADIUS = 3;
    private static final double STANDING_SPEED = 0.3;
    private static final long MAXIMUM_WAIT_MILLIS = 2000;
    private static final double MILLIS_PER_SECOND = 1000.0;

    private final FrameSequence sequence = new FrameSequence();
    private PlayerSpot waiting;
    private long waitedMillis;
    private long longestMillis;
    private int overlongWaits;

    record Tally(int overlongWaits, long longestMillis) {

        Tally plus(Tally other) {
            long longest = Math.max(longestMillis, other.longestMillis);
            return new Tally(overlongWaits + other.overlongWaits, longest);
        }

        List<Row> rows() {
            String value = "la più lunga " + number(longestMillis / MILLIS_PER_SECOND, 1) + " s, oltre 2 s: "
                    + overlongWaits;
            Outcome outcome = Outcome.of(longestMillis <= MAXIMUM_WAIT_MILLIS);
            Row row = new Row(CRITERION, "attesa del portatore con un avversario entro 3 m", "nessuna oltre 2 s",
                    value, outcome);
            return List.of(row);
        }
    }

    @Override
    public void frameRecorded(MotionFrame frame) {
        sequence.advance(frame).ifPresent(this::observe);
    }

    Tally tally() {
        return new Tally(overlongWaits, longestMillis);
    }

    private void observe(Interval interval) {
        PlayerSpot carrier = interval.keptCarrier().orElse(null);
        if (!isStandingUnderPressure(interval, carrier)) {
            waiting = null;
            return;
        }
        if (waiting == null || !FrameSequence.isSamePlayer(waiting, carrier)) {
            waiting = carrier;
            waitedMillis = 0;
        }
        boolean wasWithinLimit = waitedMillis <= MAXIMUM_WAIT_MILLIS;
        waitedMillis += interval.millis();
        longestMillis = Math.max(longestMillis, waitedMillis);
        if (wasWithinLimit && waitedMillis > MAXIMUM_WAIT_MILLIS) {
            overlongWaits++;
        }
    }

    private boolean isStandingUnderPressure(Interval interval, PlayerSpot carrier) {
        if (!interval.isInPlay() || carrier == null || FrameSequence.isGoalkeeper(carrier)) {
            return false;
        }
        return interval.speedOf(carrier) < STANDING_SPEED
                && interval.isOutfieldOpponentWithin(carrier, OPPONENT_RADIUS);
    }
}
