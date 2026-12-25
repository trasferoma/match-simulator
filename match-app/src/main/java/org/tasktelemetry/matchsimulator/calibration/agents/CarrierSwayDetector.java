package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.number;

import java.util.List;

import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Outcome;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.calibration.agents.FrameSequence.Interval;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.motion.MotionListener;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;

final class CarrierSwayDetector implements MotionListener {

    private static final String CRITERION = "11";
    private static final double OPPONENT_RADIUS = 6;
    private static final long MINIMUM_STRETCH_MILLIS = 1200;
    private static final double MAXIMUM_TURN_DEGREES = 150;
    private static final double MINIMUM_TURNING_SPEED = 0.4;
    private static final double PATH_TO_NET_RATIO = 2;
    private static final double PATH_ALLOWANCE = 1;
    private static final double MAXIMUM_SWAYS_PER_MATCH = 20;
    private static final double MILLIS_PER_SECOND = 1000.0;

    private final FrameSequence sequence = new FrameSequence();
    private Stretch stretch;
    private int sways;
    private long sampleMillis;

    record Tally(int matches, int sways, long sampleMillis) {

        Tally plus(Tally other) {
            long longest = Math.max(sampleMillis, other.sampleMillis);
            return new Tally(matches + other.matches, sways + other.sways, longest);
        }

        List<Row> rows() {
            double perMatch = (double) sways / matches;
            String value = number(perMatch, 1);
            Outcome outcome = Outcome.of(perMatch <= MAXIMUM_SWAYS_PER_MATCH);
            Row swayRow = new Row(CRITERION, "dondolii del portatore a partita", "<= 20", value, outcome);
            String interval = number(sampleMillis / MILLIS_PER_SECOND, 1) + " s";
            Row intervalRow = Row.info(CRITERION, "intervallo fra le istantanee usato per il dondolio", interval);
            return List.of(swayRow, intervalRow);
        }
    }

    @Override
    public void frameRecorded(MotionFrame frame) {
        sequence.advance(frame).ifPresent(this::observe);
    }

    Tally finish() {
        closeStretch();
        return new Tally(1, sways, sampleMillis);
    }

    private void observe(Interval interval) {
        sampleMillis = Math.max(sampleMillis, interval.millis());
        MotionFrame frame = interval.to();
        PlayerSpot carrier = frame.ball().carrier().orElse(null);
        if (!isContested(interval, carrier)) {
            closeStretch();
            return;
        }
        if (stretch == null || !stretch.belongsTo(carrier)) {
            closeStretch();
            stretch = new Stretch(carrier);
            return;
        }
        stretch.extend(carrier, interval.millis());
    }

    private boolean isContested(Interval interval, PlayerSpot carrier) {
        if (interval.to().stopped() || carrier == null || FrameSequence.isGoalkeeper(carrier)) {
            return false;
        }
        return interval.isOutfieldOpponentWithin(carrier, OPPONENT_RADIUS);
    }

    private void closeStretch() {
        if (stretch != null && stretch.isSway()) {
            sways++;
        }
        stretch = null;
    }

    private static final class Stretch {

        private final PlayerSpot start;
        private PlayerSpot last;
        private long millis;
        private double path;
        private double turnDegrees;
        private double velocityX;
        private double velocityY;

        private Stretch(PlayerSpot start) {
            this.start = start;
            this.last = start;
        }

        private boolean belongsTo(PlayerSpot carrier) {
            return FrameSequence.isSamePlayer(start, carrier);
        }

        private void extend(PlayerSpot next, long elapsedMillis) {
            double seconds = elapsedMillis / MILLIS_PER_SECOND;
            double nextVelocityX = (next.x() - last.x()) / seconds;
            double nextVelocityY = (next.y() - last.y()) / seconds;
            turnDegrees += turnTowards(nextVelocityX, nextVelocityY);
            path += FrameSequence.distance(last.x(), last.y(), next.x(), next.y());
            millis += elapsedMillis;
            velocityX = nextVelocityX;
            velocityY = nextVelocityY;
            last = next;
        }

        private double turnTowards(double nextVelocityX, double nextVelocityY) {
            double speed = FrameSequence.distance(0, 0, velocityX, velocityY);
            double nextSpeed = FrameSequence.distance(0, 0, nextVelocityX, nextVelocityY);
            if (speed <= MINIMUM_TURNING_SPEED || nextSpeed <= MINIMUM_TURNING_SPEED) {
                return 0;
            }
            double cross = velocityX * nextVelocityY - velocityY * nextVelocityX;
            double dot = velocityX * nextVelocityX + velocityY * nextVelocityY;
            double radians = Math.atan2(cross, dot);
            double degrees = Math.toDegrees(radians);
            return Math.abs(degrees);
        }

        private boolean isSway() {
            if (millis < MINIMUM_STRETCH_MILLIS) {
                return false;
            }
            double net = FrameSequence.distance(start.x(), start.y(), last.x(), last.y());
            return turnDegrees > MAXIMUM_TURN_DEGREES || path > PATH_TO_NET_RATIO * net + PATH_ALLOWANCE;
        }
    }
}
