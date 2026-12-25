package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import java.util.List;

public final class PileUpChoreography implements Choreography {

    private final Ring pile;

    public PileUpChoreography(ChoreographyStage stage) {
        double radius = stage.config().pileRadius();
        PitchPoint scored = stage.scorerPosition();
        PitchPoint centre = stage.inside(scored, radius + stage.config().edgeInset());
        this.pile = new Ring(centre, radius);
    }

    @Override
    public PitchPoint meetingPoint() {
        return pile.centre();
    }

    @Override
    public Formation formationAt(int step, int mates) {
        List<PitchPoint> onTop = pile.spread(mates);
        return new Formation(pile.centre(), onTop);
    }
}
