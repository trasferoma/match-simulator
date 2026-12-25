package org.tasktelemetry.matchsimulator.engine.agents.rules.celebration;

import java.util.List;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchGeometry;
import org.tasktelemetry.matchsimulator.engine.config.agents.CelebrationConfig;

public final class AeroplaneChoreography implements Choreography {

    private final ChoreographyStage stage;
    private final CelebrationConfig.Aeroplane flight;
    private final PitchPoint takeOff;

    public AeroplaneChoreography(ChoreographyStage stage) {
        this.stage = stage;
        this.flight = stage.config().aeroplane();
        double margin = flight.amplitude() + stage.config().edgeInset();
        double axisY = PitchGeometry.clamp(stage.scorer().y(), margin, stage.geometry().width() - margin);
        this.takeOff = new PitchPoint(stage.scorer().x(), axisY);
    }

    @Override
    public PitchPoint meetingPoint() {
        int halfTime = stage.config().steps() / 2;
        double x = homewardX(halfTime);
        PitchPoint middle = new PitchPoint(x, takeOff.y());
        return stage.inside(middle, stage.config().edgeInset());
    }

    @Override
    public Formation formationAt(int step, int mates) {
        PitchPoint aim = weaveAt(step + flight.leadSteps());
        PitchPoint scorerNow = stage.scorerPosition();
        double reach = flight.fanDistance() + flight.fanStagger();
        PitchPoint anchor = stage.inside(scorerNow, reach);
        List<PitchPoint> fan = IntStream.range(0, mates)
                .mapToObj(place -> fanSpot(anchor, place, mates))
                .toList();
        return new Formation(aim, fan);
    }

    @Override
    public double scorerPace() {
        return stage.config().leaderPace();
    }

    private PitchPoint weaveAt(int step) {
        double x = homewardX(step);
        double phase = 2 * Math.PI * step / flight.periodSteps();
        double y = takeOff.y() + flight.amplitude() * StrictMath.sin(phase);
        PitchPoint aim = new PitchPoint(x, y);
        return stage.inside(aim, stage.config().edgeInset());
    }

    private double homewardX(int step) {
        double travelled = flight.advanceSpeed() * step * stage.stepSeconds();
        MatchSide side = stage.scorer().side();
        return takeOff.x() - stage.geometry().forward(side, travelled);
    }

    private PitchPoint fanSpot(PitchPoint anchor, int place, int mates) {
        double angle = flight.fanSpread() * ((place + 1.0 / 2) / mates - 1.0 / 2);
        double radius = flight.fanDistance() + (place % 2) * flight.fanStagger();
        double behind = radius * StrictMath.cos(angle);
        MatchSide side = stage.scorer().side();
        double x = anchor.x() + stage.geometry().forward(side, behind);
        double y = anchor.y() + radius * StrictMath.sin(angle);
        return new PitchPoint(x, y);
    }
}
