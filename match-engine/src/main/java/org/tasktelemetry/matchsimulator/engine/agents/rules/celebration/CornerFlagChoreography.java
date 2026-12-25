package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;

public final class CornerFlagChoreography implements Choreography {

    private final PitchPoint flag;
    private final Ring huddle;

    public CornerFlagChoreography(ChoreographyStage stage) {
        this.flag = nearerFlag(stage);
        this.huddle = new Ring(flag, stage.config().huddleRadius());
    }

    @Override
    public PitchPoint meetingPoint() {
        return flag;
    }

    @Override
    public Formation formationAt(int step, int mates) {
        List<PitchPoint> around = huddle.spread(mates);
        return new Formation(flag, around);
    }

    private static PitchPoint nearerFlag(ChoreographyStage stage) {
        PitchGeometry geometry = stage.geometry();
        double inset = stage.config().flagInset();
        MatchSide conceding = stage.scorer().side().opposite();
        double x = geometry.xAtDepth(conceding, inset);
        double y = stage.scorer().y() < geometry.centreY() ? inset : geometry.width() - inset;
        return new PitchPoint(x, y);
    }
}
