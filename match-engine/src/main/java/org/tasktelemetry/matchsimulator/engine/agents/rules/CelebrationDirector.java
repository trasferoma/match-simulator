package org.tasktelemetry.matchsimulator.engine.agents.rules;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.agents.movement.PlayerMotion;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.Choreography;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.ChoreographyPicker;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.Formation;
import org.tasktelemetry.matchsimulator.engine.agents.rules.celebration.PitchPoint;
import org.tasktelemetry.matchsimulator.engine.config.agents.RestartConfig;
import org.tasktelemetry.matchsimulator.engine.state.Score;

public final class CelebrationDirector {

    private final ChoreographyPicker choreographies;
    private final RestartConfig config;
    private final PlayerMotion motion;
    private final double stepSeconds;
    private Choreography choreography;
    private PitchAgents.Agent scorer;
    private List<PitchAgents.Agent> mates = List.of();
    private int elapsedSteps;

    public CelebrationDirector(ChoreographyPicker choreographies, RestartConfig config, PlayerMotion motion,
            double stepSeconds) {
        this.choreographies = Objects.requireNonNull(choreographies, "choreography picker must not be null");
        this.config = Objects.requireNonNull(config, "restart configuration must not be null");
        this.motion = Objects.requireNonNull(motion, "player motion must not be null");
        this.stepSeconds = stepSeconds;
    }

    public void start(PitchAgents agents, PitchAgents.Agent newScorer, Score score) {
        scorer = Objects.requireNonNull(newScorer, "scorer must not be null");
        elapsedSteps = 0;
        choreography = choreographies.pick(scorer, score);
        PitchPoint meetingPoint = choreography.meetingPoint();
        mates = matesInReach(agents, meetingPoint);
    }

    public void stop() {
        scorer = null;
        choreography = null;
        mates = List.of();
    }

    public void direct() {
        if (!isUnderWay()) {
            return;
        }
        Formation formation = choreography.formationAt(elapsedSteps, mates.size());
        double scorerSpeed = runningSpeed(scorer) * choreography.scorerPace();
        send(scorer, formation.scorer(), scorerSpeed);
        gather(formation.mates());
    }

    public boolean elapse() {
        boolean wasUnderWay = isUnderWay();
        elapsedSteps++;
        return wasUnderWay && !isUnderWay();
    }

    public boolean isCelebrating(PitchAgents.Agent agent) {
        return agent == scorer || mates.contains(agent);
    }

    private boolean isUnderWay() {
        return scorer != null && !scorer.hasLeft() && elapsedSteps < config.celebration().steps();
    }

    private List<PitchAgents.Agent> matesInReach(PitchAgents agents, PitchPoint meetingPoint) {
        Comparator<PitchAgents.Agent> closestFirst = Comparator
                .comparingDouble(mate -> distanceBetween(mate, meetingPoint));
        return agents.onSide(scorer.side()).stream()
                .filter(mate -> canJoin(mate, meetingPoint))
                .sorted(closestFirst)
                .limit(config.celebration().maxMates())
                .toList();
    }

    private boolean canJoin(PitchAgents.Agent mate, PitchPoint meetingPoint) {
        if (mate == scorer || mate.isGoalkeeper()) {
            return false;
        }
        double speed = runningSpeed(mate);
        double reach = speed * config.celebration().reachSteps() * stepSeconds;
        double distance = distanceBetween(mate, meetingPoint);
        return distance <= reach;
    }

    private double distanceBetween(PitchAgents.Agent agent, PitchPoint point) {
        return PitchGeometry.distance(agent.x(), agent.y(), point.x(), point.y());
    }

    private void gather(List<PitchPoint> spots) {
        for (int index = 0; index < mates.size(); index++) {
            PitchAgents.Agent mate = mates.get(index);
            if (!mate.hasLeft()) {
                double speed = runningSpeed(mate);
                send(mate, spots.get(index), speed);
            }
        }
    }

    private void send(PitchAgents.Agent agent, PitchPoint spot, double speed) {
        agent.headTo(spot.x(), spot.y(), speed);
    }

    private double runningSpeed(PitchAgents.Agent agent) {
        return motion.topSpeed(agent) * config.movement().runSpeedShare();
    }
}
