package org.tasktelemetry.matchsimulator.calibration.agents;

import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;
import org.tasktelemetry.matchsimulator.engine.team.Role;

final class FrameSequence {

    private static final double MILLIS_PER_SECOND = 1000.0;

    private MotionFrame previous;

    record Interval(MotionFrame from, MotionFrame to, long millis) {

        boolean isInPlay() {
            return !from.stopped() && !to.stopped();
        }

        Optional<PlayerSpot> keptCarrier() {
            Optional<PlayerSpot> before = from.ball().carrier();
            return to.ball().carrier()
                    .filter(carrier -> before.filter(earlier -> isSamePlayer(earlier, carrier)).isPresent());
        }

        double metresRunBy(PlayerSpot spot) {
            for (PlayerSpot earlier : from.players()) {
                if (isSamePlayer(earlier, spot)) {
                    return distance(earlier.x(), earlier.y(), spot.x(), spot.y());
                }
            }
            return 0;
        }

        double speedOf(PlayerSpot spot) {
            double metres = metresRunBy(spot);
            return metres * MILLIS_PER_SECOND / millis;
        }

        boolean isAnyOpponentWithin(PlayerSpot carrier, double metres) {
            return to.players().stream()
                    .filter(spot -> spot.side() != carrier.side())
                    .anyMatch(spot -> isWithin(spot, carrier, metres));
        }

        boolean isOutfieldOpponentWithin(PlayerSpot carrier, double metres) {
            return to.players().stream()
                    .filter(spot -> spot.side() != carrier.side())
                    .filter(spot -> !isGoalkeeper(spot))
                    .anyMatch(spot -> isWithin(spot, carrier, metres));
        }
    }

    Optional<Interval> advance(MotionFrame frame) {
        MotionFrame before = previous;
        previous = frame;
        if (before == null || before.period() != frame.period()) {
            return Optional.empty();
        }
        long millis = Math.round((frame.periodSeconds() - before.periodSeconds()) * MILLIS_PER_SECOND);
        if (millis <= 0) {
            return Optional.empty();
        }
        Interval interval = new Interval(before, frame, millis);
        return Optional.of(interval);
    }

    static boolean isGoalkeeper(PlayerSpot spot) {
        return spot.player().role() == Role.GOALKEEPER;
    }

    static boolean isSamePlayer(PlayerSpot first, PlayerSpot second) {
        return first.side() == second.side() && first.player().equals(second.player());
    }

    static boolean isWithin(PlayerSpot first, PlayerSpot second, double metres) {
        return distance(first.x(), first.y(), second.x(), second.y()) <= metres;
    }

    static double distance(double fromX, double fromY, double toX, double toY) {
        double alongX = toX - fromX;
        double alongY = toY - fromY;
        return Math.sqrt(alongX * alongX + alongY * alongY);
    }
}
