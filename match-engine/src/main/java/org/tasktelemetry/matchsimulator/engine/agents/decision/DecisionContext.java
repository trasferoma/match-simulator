package org.tasktelemetry.matchsimulator.engine.agents.decision;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.agents.ability.AbilitySheet;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.agents.tactics.SidePlans;

public record DecisionContext(PitchGeometry geometry, PitchReader reader, AbilitySheet abilities,
        MatchRandom random, SidePlans plans) {

    public DecisionContext {
        Objects.requireNonNull(geometry, "pitch geometry must not be null");
        Objects.requireNonNull(reader, "pitch reader must not be null");
        Objects.requireNonNull(abilities, "ability sheet must not be null");
        Objects.requireNonNull(random, "match random must not be null");
        Objects.requireNonNull(plans, "side plans must not be null");
    }

    public double signedDraw() {
        return random.nextDouble() * 2 - 1;
    }
}
