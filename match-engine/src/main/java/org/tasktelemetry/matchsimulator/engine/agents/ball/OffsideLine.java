package org.tasktelemetry.matchsimulator.engine.agents.ball;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;

public final class OffsideLine {

    private final PitchGeometry geometry;

    public OffsideLine(PitchGeometry geometry) {
        this.geometry = geometry;
    }

    public double depthFor(PitchAgents agents, MatchSide attacking, double ballX) {
        return depthFor(agents, attacking, ballX, PitchAgents.Agent::x);
    }

    public double depthOnceArrivedFor(PitchAgents agents, MatchSide attacking, double ballX) {
        return depthFor(agents, attacking, ballX, PitchAgents.Agent::targetX);
    }

    private double depthFor(PitchAgents agents, MatchSide attacking, double ballX,
            ToDoubleFunction<PitchAgents.Agent> position) {
        double deepest = 0;
        double secondDeepest = 0;
        MatchSide defending = attacking.opposite();
        for (PitchAgents.Agent agent : agents.onSide(defending)) {
            double x = position.applyAsDouble(agent);
            double depth = geometry.depthOf(attacking, x);
            if (depth > deepest) {
                secondDeepest = deepest;
                deepest = depth;
            } else if (depth > secondDeepest) {
                secondDeepest = depth;
            }
        }
        double ballDepth = geometry.depthOf(attacking, ballX);
        double furthest = Math.max(secondDeepest, ballDepth);
        double halfway = geometry.centreX();
        return Math.max(furthest, halfway);
    }

    public boolean isBeyond(PitchAgents.Agent agent, double line) {
        return geometry.depthOf(agent.side(), agent.x()) > line;
    }

    public List<PitchAgents.Agent> beyondTheLine(PitchAgents agents, PitchAgents.Agent passer) {
        double line = depthFor(agents, passer.side(), passer.x());
        List<PitchAgents.Agent> offside = new ArrayList<>();
        for (PitchAgents.Agent mate : agents.onSide(passer.side())) {
            if (mate != passer && isBeyond(mate, line)) {
                offside.add(mate);
            }
        }
        return offside;
    }
}
