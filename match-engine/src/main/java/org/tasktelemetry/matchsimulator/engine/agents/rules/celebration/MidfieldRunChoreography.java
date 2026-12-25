package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import java.util.List;

public final class MidfieldRunChoreography implements Choreography {

    private final ChoreographyStage stage;
    private final PitchPoint centre;
    private final PitchPoint halfWay;

    public MidfieldRunChoreography(ChoreographyStage stage) {
        this.stage = stage;
        this.centre = new PitchPoint(stage.geometry().centreX(), stage.geometry().centreY());
        double x = (stage.scorer().x() + centre.x()) / 2;
        double y = (stage.scorer().y() + centre.y()) / 2;
        this.halfWay = new PitchPoint(x, y);
    }

    @Override
    public PitchPoint meetingPoint() {
        return halfWay;
    }

    @Override
    public Formation formationAt(int step, int mates) {
        double radius = stage.config().huddleRadius();
        PitchPoint scorerNow = stage.scorerPosition();
        PitchPoint anchor = stage.inside(scorerNow, radius);
        Ring chasers = new Ring(anchor, radius);
        List<PitchPoint> around = chasers.spread(mates);
        return new Formation(centre, around);
    }

    @Override
    public double scorerPace() {
        return stage.config().leaderPace();
    }
}
