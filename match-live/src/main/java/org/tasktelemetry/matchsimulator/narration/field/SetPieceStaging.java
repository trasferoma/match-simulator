package org.tasktelemetry.matchsimulator.narration.field;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.Offset;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig.SectorHeights;

public record SetPieceStaging(
        double pitchLengthMetres,
        double pitchWidthMetres,
        GoalKick goalKick,
        Offset takerBehindBall,
        double cornerCentralBand,
        FreeKickWall wall,
        Penalty penalty) {

    private static final double MAX_CENTRAL_BAND = 0.5;

    public SetPieceStaging {
        requireAboveZero("pitchLengthMetres", pitchLengthMetres);
        requireAboveZero("pitchWidthMetres", pitchWidthMetres);
        Objects.requireNonNull(goalKick, "choreography parameter setPieceStaging.goalKick must not be null");
        Objects.requireNonNull(takerBehindBall,
                "choreography parameter setPieceStaging.takerBehindBall must not be null");
        Objects.requireNonNull(wall, "choreography parameter setPieceStaging.wall must not be null");
        Objects.requireNonNull(penalty, "choreography parameter setPieceStaging.penalty must not be null");
        ChoreographyConfig.requireWithin("setPieceStaging.cornerCentralBand", cornerCentralBand, 0.0,
                MAX_CENTRAL_BAND);
        double ballMetres = goalKick.ballMetres();
        double wallDistance = wall.distanceMetres();
        double spotMetres = penalty.spotMetres();
        double defendersLine = penalty.defendersLineMetres();
        double attackersLine = penalty.attackersLineMetres();
        requireMetresWithinPitch("goalKick.ballMetres", ballMetres, pitchLengthMetres);
        requireMetresWithinPitch("wall.distanceMetres", wallDistance, pitchLengthMetres);
        requireMetresWithinPitch("penalty.spotMetres", spotMetres, pitchLengthMetres);
        requireMetresWithinPitch("penalty.defendersLineMetres", defendersLine, pitchLengthMetres);
        requireMetresWithinPitch("penalty.attackersLineMetres", attackersLine, pitchLengthMetres);
    }

    public static SetPieceStaging defaults() {
        double pitchLengthMetres = 105.0;
        double pitchWidthMetres = 68.0;
        GoalKick goalKick = defaultGoalKick(pitchLengthMetres);
        Offset takerBehindBall = new Offset(0.012, 0.03);
        double cornerCentralBand = 0.06;
        FreeKickWall wall = new FreeKickWall(9.15, 4, 1.4);
        Penalty penalty = new Penalty(11.0, 20.5, 22.0, 0.7, 0.01);
        return new SetPieceStaging(pitchLengthMetres, pitchWidthMetres, goalKick, takerBehindBall,
                cornerCentralBand, wall, penalty);
    }

    private static GoalKick defaultGoalKick(double pitchLengthMetres) {
        double goalAreaMetres = 5.5;
        double penaltyAreaMetres = 16.5;
        double goalkeeper = goalAreaMetres / pitchLengthMetres;
        double defenders = penaltyAreaMetres / pitchLengthMetres;
        double midfielders = 0.38;
        double forwards = 0.54;
        SectorHeights heights = new SectorHeights(goalkeeper, defenders, midfielders, forwards);
        double width = 1.0;
        return new GoalKick(goalAreaMetres, heights, width);
    }

    public double lengthFraction(double metres) {
        return metres / pitchLengthMetres;
    }

    public double widthFraction(double metres) {
        return metres / pitchWidthMetres;
    }

    private static void requireMetresWithinPitch(String parameter, double metres, double pitchLengthMetres) {
        ChoreographyConfig.requireWithin("setPieceStaging." + parameter, metres, 0.0, pitchLengthMetres);
    }

    private static void requireAboveZero(String parameter, double value) {
        boolean isAboveZero = value > 0.0 && !Double.isInfinite(value);
        if (!isAboveZero) {
            throw new IllegalArgumentException("choreography parameter setPieceStaging." + parameter
                    + " must be finite and above 0, was " + value);
        }
    }

    public record FreeKickWall(double distanceMetres, int size, double spacingMetres) {

        public FreeKickWall {
            if (size < 1) {
                throw new IllegalArgumentException(
                        "choreography parameter setPieceStaging.wall.size must be at least 1, was " + size);
            }
            requireAboveZero("wall.spacingMetres", spacingMetres);
        }
    }

    public record Penalty(double spotMetres, double defendersLineMetres, double attackersLineMetres,
            double lineWidth, double goalkeeperHeight) {

        public Penalty {
            ChoreographyConfig.requireWidth("setPieceStaging.penalty.lineWidth", lineWidth);
            ChoreographyConfig.requireWithin("setPieceStaging.penalty.goalkeeperHeight", goalkeeperHeight, 0.0, 1.0);
        }
    }

    public record GoalKick(double ballMetres, SectorHeights heights, double width) {

        public GoalKick {
            Objects.requireNonNull(heights, "choreography parameter setPieceStaging.goalKick.heights must not be null");
            ChoreographyConfig.requireWidth("setPieceStaging.goalKick.width", width);
        }
    }
}
