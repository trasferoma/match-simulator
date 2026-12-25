package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import java.util.List;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.CelebrationConfig;

public final class CongaLineChoreography implements Choreography {

    private final ChoreographyStage stage;
    private final Trail trail = new Trail();
    private final double lineY;
    private final PitchPoint firstAim;

    public CongaLineChoreography(ChoreographyStage stage) {
        this.stage = stage;
        PitchGeometry geometry = stage.geometry();
        double inset = stage.config().edgeInset();
        this.lineY = stage.scorer().y() < geometry.centreY() ? inset : geometry.width() - inset;
        PitchPoint start = stage.scorerPosition();
        PitchPoint tail = tailInfield(start);
        trail.extend(tail);
        trail.extend(start);
        this.firstAim = aheadOnTheLine(start);
    }

    @Override
    public PitchPoint meetingPoint() {
        return firstAim;
    }

    @Override
    public Formation formationAt(int step, int mates) {
        PitchPoint scorerNow = stage.scorerPosition();
        PitchPoint walked = stage.inside(scorerNow, 0);
        trail.extend(walked);
        PitchPoint aim = aheadOnTheLine(scorerNow);
        double spacing = stage.config().conga().spacing();
        List<PitchPoint> line = IntStream.rangeClosed(1, mates)
                .mapToObj(place -> trail.behind(place * spacing))
                .toList();
        return new Formation(aim, line);
    }

    @Override
    public double scorerPace() {
        return stage.config().leaderPace();
    }

    private PitchPoint tailInfield(PitchPoint start) {
        CelebrationConfig config = stage.config();
        double length = config.conga().spacing() * config.maxMates();
        double infield = start.y() < stage.geometry().centreY() ? length : -length;
        return new PitchPoint(start.x(), start.y() + infield);
    }

    private PitchPoint aheadOnTheLine(PitchPoint from) {
        double ahead = stage.config().conga().ahead();
        double homeward = stage.geometry().forward(stage.scorer().side(), -ahead);
        PitchPoint aim = new PitchPoint(from.x() + homeward, lineY);
        return stage.inside(aim, stage.config().edgeInset());
    }
}
