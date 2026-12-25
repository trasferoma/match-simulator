package org.tasktelemetry.matchsimulator.engine.agents.ability;

import java.util.LinkedHashMap;
import java.util.Map;

import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;

public final class AbilitySheet {

    private final Map<PitchAgents.Agent, EffectiveAbilities> abilities = new LinkedHashMap<>();

    public void enter(PitchAgents.Agent agent, EffectiveAbilities effective) {
        abilities.put(agent, effective);
        double pace = effective.paceRating();
        agent.usePace(pace);
    }

    public EffectiveAbilities of(PitchAgents.Agent agent) {
        return abilities.get(agent);
    }
}
