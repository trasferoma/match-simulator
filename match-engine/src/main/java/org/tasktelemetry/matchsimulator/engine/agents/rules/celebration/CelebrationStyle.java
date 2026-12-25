package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import java.util.function.Function;

public enum CelebrationStyle {

    CORNER_FLAG(CornerFlagChoreography::new),
    MIDFIELD_RUN(MidfieldRunChoreography::new),
    ROUND_DANCE(RoundDanceChoreography::new),
    CONGA_LINE(CongaLineChoreography::new),
    AEROPLANE(AeroplaneChoreography::new),
    PILE_UP(PileUpChoreography::new);

    private final Function<ChoreographyStage, Choreography> factory;

    CelebrationStyle(Function<ChoreographyStage, Choreography> factory) {
        this.factory = factory;
    }

    public Choreography choreographyOn(ChoreographyStage stage) {
        return factory.apply(stage);
    }
}
