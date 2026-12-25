package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import java.util.List;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.agents.CelebrationConfig;

public final class RoundDanceChoreography implements Choreography {

    private final Ring circle;
    private final double startAngle;
    private final double turnPerStep;

    public RoundDanceChoreography(ChoreographyStage stage) {
        CelebrationConfig.Circle layout = stage.config().circle();
        MatchSide conceding = stage.scorer().side().opposite();
        double x = stage.geometry().xAtDepth(conceding, layout.depth());
        PitchPoint centre = new PitchPoint(x, stage.geometry().centreY());
        this.circle = new Ring(centre, layout.radius());
        this.startAngle = StrictMath.atan2(stage.scorer().y() - centre.y(), stage.scorer().x() - centre.x());
        this.turnPerStep = layout.speed() * stage.stepSeconds() / layout.radius();
    }

    @Override
    public PitchPoint meetingPoint() {
        return circle.centre();
    }

    @Override
    public Formation formationAt(int step, int mates) {
        double turned = startAngle + turnPerStep * step;
        int dancers = mates + 1;
        PitchPoint scorerSpot = circle.at(turned);
        List<PitchPoint> others = IntStream.range(1, dancers)
                .mapToObj(place -> placeOnCircle(turned, place, dancers))
                .toList();
        return new Formation(scorerSpot, others);
    }

    private PitchPoint placeOnCircle(double turned, int place, int dancers) {
        double angle = turned + 2 * Math.PI * place / dancers;
        return circle.at(angle);
    }
}
