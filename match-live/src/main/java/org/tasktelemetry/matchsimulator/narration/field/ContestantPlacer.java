package org.tasktelemetry.matchsimulator.narration.field;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.Offset;
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer.Placement;

final class ContestantPlacer {

    private final ChoreographyConfig config;

    ContestantPlacer(ChoreographyConfig config) {
        this.config = config;
    }

    Placement besideTheBall(Placement placement, FieldPlayer contestant, MatchSide referenceSide) {
        PitchPoint ball = placement.ball();
        Offset offset = config.opponentBesideBall();
        PitchPoint spot = besideThePoint(referenceSide, ball, offset);
        return placement.withPlayerAt(contestant, spot);
    }

    PitchPoint besideThePoint(MatchSide side, PitchPoint point, Offset offset) {
        PitchPoint inTeamFrame = facing(side, point);
        double margin = config.sideMargin();
        double shiftedX = inTeamFrame.x() + offset.lateral();
        double shiftedY = inTeamFrame.y() + offset.ahead();
        double x = clamp(shiftedX, margin, 1.0 - margin);
        double y = clamp(shiftedY, 0.0, 1.0);
        PitchPoint beside = new PitchPoint(x, y);
        return facing(side, beside);
    }

    PitchPoint behindThePoint(MatchSide side, PitchPoint point, Offset offset) {
        PitchPoint inTeamFrame = facing(side, point);
        double margin = config.sideMargin();
        double shiftedX = inTeamFrame.x() - offset.lateral();
        double shiftedY = inTeamFrame.y() - offset.ahead();
        double x = clamp(shiftedX, margin, 1.0 - margin);
        double y = clamp(shiftedY, 0.0, 1.0);
        PitchPoint behind = new PitchPoint(x, y);
        return facing(side, behind);
    }

    static PitchPoint facing(MatchSide side, PitchPoint point) {
        return switch (side) {
            case HOME -> point;
            case AWAY -> rotated(point);
        };
    }

    private static PitchPoint rotated(PitchPoint point) {
        double x = 1.0 - point.x();
        double y = 1.0 - point.y();
        return new PitchPoint(x, y);
    }

    static double clamp(double value, double lowest, double highest) {
        double notAboveTheHighest = Math.min(highest, value);
        return Math.max(lowest, notAboveTheHighest);
    }
}
