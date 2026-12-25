package org.tasktelemetry.matchsimulator.calibration.agents;

import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.motion.BallSpot;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.motion.MotionListener;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

final class MotionFrames {

    private static final double SECONDS_BETWEEN_FRAMES = 0.2;

    private static final PlayerAttributes ORDINARY = new PlayerAttributes(65, 65, 65, 65, 65, 65, 65, 65, 65);

    private MotionFrames() {
    }

    static PlayerSpot outfield(String name, MatchSide side, double x, double y) {
        Player player = new Player(name, Role.MIDFIELDER, Player.DEFAULT_AGE, ORDINARY);
        return new PlayerSpot(player, side, x, y);
    }

    static PlayerSpot keeper(String name, MatchSide side, double x, double y) {
        Player player = new Player(name, Role.GOALKEEPER, Player.DEFAULT_AGE, ORDINARY);
        return new PlayerSpot(player, side, x, y);
    }

    static void feedCarried(MotionListener listener, int index, boolean stopped, PlayerSpot carrier,
            PlayerSpot opponent) {
        Optional<PlayerSpot> holder = Optional.of(carrier);
        BallSpot ball = new BallSpot(carrier.x(), carrier.y(), 0, holder);
        List<PlayerSpot> players = List.of(carrier, opponent);
        feed(listener, index, stopped, ball, players);
    }

    static void feedLoose(MotionListener listener, int index, boolean stopped, List<PlayerSpot> players) {
        Optional<PlayerSpot> nobody = Optional.empty();
        BallSpot ball = new BallSpot(0, 0, 0, nobody);
        feed(listener, index, stopped, ball, players);
    }

    static void feedBallAtHeight(MotionListener listener, int index, double height) {
        Optional<PlayerSpot> nobody = Optional.empty();
        BallSpot ball = new BallSpot(0, 0, height, nobody);
        List<PlayerSpot> players = List.of();
        feed(listener, index, false, ball, players);
    }

    private static void feed(MotionListener listener, int index, boolean stopped, BallSpot ball,
            List<PlayerSpot> players) {
        double seconds = index * SECONDS_BETWEEN_FRAMES;
        MotionFrame frame = new MotionFrame(MatchPeriod.FIRST_HALF, seconds, MatchSide.HOME, stopped, players,
                ball);
        listener.frameRecorded(frame);
    }
}
