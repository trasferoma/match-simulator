package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import java.util.List;

public record Formation(PitchPoint scorer, List<PitchPoint> mates) {

    public Formation {
        mates = List.copyOf(mates);
    }
}
