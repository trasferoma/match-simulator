package org.tasktelemetry.matchsimulator.narration.field;

import static org.tasktelemetry.matchsimulator.narration.field.ContestantPlacer.clamp;
import static org.tasktelemetry.matchsimulator.narration.field.ContestantPlacer.facing;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer.Placement;
import org.tasktelemetry.matchsimulator.narration.field.SetPieceStaging.FreeKickWall;

final class WallPlacer {

    private static final double MIDDLE = 0.5;
    private static final double GOAL_LINE = 1.0;

    private final SetPieceStaging staging;
    private final NearestOpponentFinder nearestOpponentFinder = new NearestOpponentFinder();

    WallPlacer(SetPieceStaging staging) {
        this.staging = staging;
    }

    Placement withWall(Placement standing, MatchSide attackers, FieldLineups lineups) {
        FreeKickWall wall = staging.wall();
        MatchSide defenders = attackers.opposite();
        int wallSize = wall.size();
        List<FieldPlayer> wallPlayers = nearestOpponentFinder.closestOutfieldPlayersToBall(standing, defenders,
                lineups, wallSize);
        PitchPoint ball = standing.ball();
        PitchPoint ballInTeamFrame = facing(attackers, ball);
        int playersInWall = wallPlayers.size();
        Placement placement = standing;
        for (int index = 0; index < playersInWall; index++) {
            PitchPoint spotInTeamFrame = wallSpot(ballInTeamFrame, index, playersInWall);
            PitchPoint spot = facing(attackers, spotInTeamFrame);
            FieldPlayer wallPlayer = wallPlayers.get(index);
            placement = placement.withPlayerAt(wallPlayer, spot);
        }
        return placement;
    }

    private PitchPoint wallSpot(PitchPoint ball, int index, int wallSize) {
        FreeKickWall wall = staging.wall();
        double ballX = ball.x();
        double ballY = ball.y();
        double towardsGoalX = (MIDDLE - ballX) * staging.pitchWidthMetres();
        double towardsGoalY = (GOAL_LINE - ballY) * staging.pitchLengthMetres();
        double distanceToGoal = Math.hypot(towardsGoalX, towardsGoalY);
        double unitAlongX = towardsGoalX / distanceToGoal;
        double unitAlongY = towardsGoalY / distanceToGoal;
        double configuredDistance = wall.distanceMetres();
        double wallDistance = Math.min(configuredDistance, distanceToGoal);
        double centredIndex = index - (wallSize - 1) / 2.0;
        double sideways = centredIndex * wall.spacingMetres();
        double metresX = unitAlongX * wallDistance - unitAlongY * sideways;
        double metresY = unitAlongY * wallDistance + unitAlongX * sideways;
        double shiftX = staging.widthFraction(metresX);
        double shiftY = staging.lengthFraction(metresY);
        double x = clamp(ballX + shiftX, 0.0, 1.0);
        double y = clamp(ballY + shiftY, 0.0, 1.0);
        return new PitchPoint(x, y);
    }
}
