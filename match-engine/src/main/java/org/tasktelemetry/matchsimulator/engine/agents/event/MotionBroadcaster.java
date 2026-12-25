package org.tasktelemetry.matchsimulator.engine.agents.event;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.agents.ball.BallInPlay;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.motion.BallSpot;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.motion.MotionListener;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;

public final class MotionBroadcaster {

    private final MotionListener listener;
    private final PitchAgents agents;
    private final BallInPlay ball;
    private final int frameSteps;
    private final double stepSeconds;
    private MatchPeriod period = MatchPeriod.BEFORE_KICK_OFF;
    private int periodSteps;
    private boolean playHeld;

    private MotionBroadcaster(MotionListener listener, PitchAgents agents, BallInPlay ball, int frameSteps,
            double stepSeconds) {
        this.listener = listener;
        this.agents = agents;
        this.ball = ball;
        this.frameSteps = frameSteps;
        this.stepSeconds = stepSeconds;
    }

    public static MotionBroadcaster silent(PitchAgents agents, BallInPlay ball, int frameSteps,
            double stepSeconds) {
        return new MotionBroadcaster(null, agents, ball, frameSteps, stepSeconds);
    }

    public static MotionBroadcaster to(MotionListener listener, PitchAgents agents, BallInPlay ball, int frameSteps,
            double stepSeconds) {
        return new MotionBroadcaster(listener, agents, ball, frameSteps, stepSeconds);
    }

    public void startPeriod(MatchPeriod starting) {
        period = starting;
        periodSteps = 0;
    }

    public void tick() {
        periodSteps++;
    }

    public void holdPlay() {
        playHeld = true;
    }

    public void resumePlay() {
        playHeld = false;
    }

    public void publishIfDue() {
        if (periodSteps % frameSteps == 0) {
            publish();
        }
    }

    public void publish() {
        if (listener == null) {
            return;
        }
        MotionFrame frame = currentFrame();
        listener.frameRecorded(frame);
    }

    private MotionFrame currentFrame() {
        List<PlayerSpot> players = new ArrayList<>();
        PlayerSpot carrier = null;
        for (PitchAgents.Agent agent : agents.all()) {
            PlayerSpot spot = new PlayerSpot(agent.player(), agent.side(), agent.x(), agent.y());
            players.add(spot);
            if (ball.isCarriedBy(agent)) {
                carrier = spot;
            }
        }
        Optional<PlayerSpot> holder = Optional.ofNullable(carrier);
        double height = ball.height();
        BallSpot ballSpot = new BallSpot(ball.x(), ball.y(), height, holder);
        double periodSeconds = periodSteps * stepSeconds;
        boolean stopped = playHeld || ball.isStopped();
        return new MotionFrame(period, periodSeconds, ball.possession(), stopped, players, ballSpot);
    }
}
