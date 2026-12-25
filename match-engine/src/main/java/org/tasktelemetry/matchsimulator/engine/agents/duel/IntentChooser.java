package org.tasktelemetry.matchsimulator.engine.agents.duel;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.decision.DecisionContext;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.TakeOnConfig;

public final class IntentChooser {

    private final TakeOnConfig.Appetite config;
    private final DecisionContext context;

    public IntentChooser(TakeOnConfig.Appetite config, DecisionContext context) {
        this.config = config;
        this.context = context;
    }

    public CarrierIntent.Plan choose(PitchAgents agents, PitchAgents.Agent carrier, PitchAgents.Agent defender,
            double chance) {
        double zone = zoneFactor(carrier);
        double space = spaceFactor(agents, carrier, defender);
        double takeOn = config.takeOn() * chance * zone * space;
        double total = takeOn + config.release() + config.shield();
        double draw = context.random().nextDouble() * total;
        if (draw < takeOn) {
            return CarrierIntent.Plan.TAKE_ON;
        }
        return draw < takeOn + config.release() ? CarrierIntent.Plan.RELEASE : CarrierIntent.Plan.SHIELD;
    }

    private double zoneFactor(PitchAgents.Agent carrier) {
        PitchGeometry geometry = context.geometry();
        double depth = geometry.depthOf(carrier.side(), carrier.x());
        if (depth < config.ownThirdDepth()) {
            return config.ownThirdFactor();
        }
        double factor = depth > config.finalThirdDepth() ? config.finalThirdFactor() : 1;
        double centreY = geometry.centreY();
        boolean wide = Math.abs(carrier.y() - centreY) > config.wideDistance();
        return wide ? factor * config.wideFactor() : factor;
    }

    private double spaceFactor(PitchAgents agents, PitchAgents.Agent carrier, PitchAgents.Agent defender) {
        double probeX = defender.x() + context.geometry().forward(carrier.side(), config.spaceProbeDepth());
        double nearest = config.openSpace() * config.openSpace();
        MatchSide defending = carrier.side().opposite();
        for (PitchAgents.Agent agent : agents.onSide(defending)) {
            if (agent != defender && !agent.isGoalkeeper()) {
                double squared = PitchGeometry.squaredDistance(agent.x(), agent.y(), probeX, defender.y());
                nearest = Math.min(nearest, squared);
            }
        }
        double share = Math.sqrt(nearest) / config.openSpace();
        return Math.max(config.leastSpaceFactor(), share);
    }
}
