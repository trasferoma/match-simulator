package org.tasktelemetry.matchsimulator.narration.field;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Role;

public record ChoreographyConfig(
        Posture withBall,
        Posture withoutBall,
        SectorHeights kickOffHeights,
        double kickOffWidth,
        LineSlide goalkeeperSlide,
        LineSlide defenceSlide,
        double lateralShift,
        double sideMargin,
        double minLineHeight,
        double maxLineHeight,
        double forwardsDistanceFromLastLine,
        Offset opponentBesideBall,
        Offset ballBesideShooter,
        SpecialPoints specialPoints,
        SetPieceStaging setPieceStaging) {

    private static final double MAX_SIDE_MARGIN = 0.5;

    public ChoreographyConfig {
        requireNotNull("withBall", withBall);
        requireNotNull("withoutBall", withoutBall);
        requireNotNull("kickOffHeights", kickOffHeights);
        requireNotNull("goalkeeperSlide", goalkeeperSlide);
        requireNotNull("defenceSlide", defenceSlide);
        requireNotNull("opponentBesideBall", opponentBesideBall);
        requireNotNull("ballBesideShooter", ballBesideShooter);
        requireNotNull("specialPoints", specialPoints);
        requireNotNull("setPieceStaging", setPieceStaging);
        requireWidth("kickOffWidth", kickOffWidth);
        requireWithin("lateralShift", lateralShift, 0.0, 1.0);
        requireWithin("sideMargin", sideMargin, 0.0, MAX_SIDE_MARGIN);
        requireWithin("minLineHeight", minLineHeight, 0.0, 1.0);
        requireWithin("maxLineHeight", maxLineHeight, 0.0, 1.0);
        requireMinimumNotAboveMaximum(minLineHeight, maxLineHeight);
        requireWithin("forwardsDistanceFromLastLine", forwardsDistanceFromLastLine, 0.0, 1.0);
        requireLinesStayOnThePitch("withBall", withBall, defenceSlide);
        requireLinesStayOnThePitch("withoutBall", withoutBall, defenceSlide);
        requireDistanceFitsBehindTheLastLine(forwardsDistanceFromLastLine, defenceSlide);
    }

    public static ChoreographyConfig defaults() {
        Posture withBall = defaultPostureWithBall();
        Posture withoutBall = defaultPostureWithoutBall();
        SectorHeights kickOffHeights = defaultKickOffHeights();
        double kickOffWidth = 0.9;
        LineSlide goalkeeperSlide = defaultGoalkeeperSlide();
        LineSlide defenceSlide = defaultDefenceSlide();
        double lateralShift = 0.18;
        double sideMargin = 0.04;
        double minLineHeight = 0.02;
        double maxLineHeight = 0.97;
        double forwardsDistanceFromLastLine = 0.025;
        Offset opponentBesideBall = defaultOpponentBesideBall();
        Offset ballBesideShooter = defaultBallBesideShooter();
        SpecialPoints specialPoints = defaultSpecialPoints();
        SetPieceStaging setPieceStaging = SetPieceStaging.defaults();
        return new ChoreographyConfig(withBall, withoutBall, kickOffHeights, kickOffWidth, goalkeeperSlide,
                defenceSlide, lateralShift, sideMargin, minLineHeight, maxLineHeight, forwardsDistanceFromLastLine,
                opponentBesideBall, ballBesideShooter, specialPoints, setPieceStaging);
    }

    private static Posture defaultPostureWithBall() {
        double width = 1.0;
        double defenceDrop = 0.0;
        double midfieldGap = 0.2;
        double forwardGap = 0.2;
        return new Posture(width, defenceDrop, midfieldGap, forwardGap);
    }

    private static Posture defaultPostureWithoutBall() {
        double width = 0.78;
        double defenceDrop = 0.06;
        double midfieldGap = 0.14;
        double forwardGap = 0.12;
        return new Posture(width, defenceDrop, midfieldGap, forwardGap);
    }

    private static SectorHeights defaultKickOffHeights() {
        double goalkeeper = 0.03;
        double defenders = 0.14;
        double midfielders = 0.29;
        double forwards = 0.44;
        return new SectorHeights(goalkeeper, defenders, midfielders, forwards);
    }

    private static LineSlide defaultGoalkeeperSlide() {
        double base = 0.03;
        double slope = 0.06;
        double lowest = 0.0;
        double highest = 1.0;
        return new LineSlide(base, slope, lowest, highest);
    }

    private static LineSlide defaultDefenceSlide() {
        double base = 0.08;
        double slope = 0.5;
        double lowest = 0.1;
        double highest = 0.52;
        return new LineSlide(base, slope, lowest, highest);
    }

    private static Offset defaultOpponentBesideBall() {
        double lateral = 0.025;
        double ahead = 0.035;
        return new Offset(lateral, ahead);
    }

    private static Offset defaultBallBesideShooter() {
        double lateral = 0.025;
        double ahead = 0.02;
        return new Offset(lateral, ahead);
    }

    private static SpecialPoints defaultSpecialPoints() {
        double goalLine = 1.0;
        PitchPoint goalMouth = new PitchPoint(0.46, goalLine);
        PitchPoint wideOfGoal = new PitchPoint(0.62, goalLine);
        PitchPoint cornerFlag = new PitchPoint(1.0, goalLine);
        PitchPoint boxCentre = new PitchPoint(0.5, 0.92);
        PitchPoint savedBall = new PitchPoint(0.5, 0.96);
        return new SpecialPoints(goalMouth, wideOfGoal, cornerFlag, boxCentre, savedBall);
    }

    static void requireNotNull(String parameter, Object value) {
        Objects.requireNonNull(value, "choreography parameter " + parameter + " must not be null");
    }

    static void requireWithin(String parameter, double value, double lowest, double highest) {
        boolean isWithin = value >= lowest && value <= highest;
        if (!isWithin) {
            throw new IllegalArgumentException("choreography parameter " + parameter + " must be finite and within ["
                    + lowest + ", " + highest + "], was " + value);
        }
    }

    static void requireWidth(String parameter, double width) {
        boolean isAboveZeroUpToTheFullPitch = width > 0.0 && width <= 1.0;
        if (!isAboveZeroUpToTheFullPitch) {
            throw new IllegalArgumentException("choreography parameter " + parameter
                    + " must be finite, above 0 and at most 1, was " + width);
        }
    }

    private static void requireMinimumNotAboveMaximum(double minLineHeight, double maxLineHeight) {
        if (minLineHeight > maxLineHeight) {
            throw new IllegalArgumentException("choreography parameter minLineHeight " + minLineHeight
                    + " must not be above maxLineHeight " + maxLineHeight);
        }
    }

    private static void requireLinesStayOnThePitch(String posture, Posture value, LineSlide defenceSlide) {
        double highestForwards = defenceSlide.highest() + value.midfieldGap() + value.forwardGap();
        boolean staysOnThePitch = highestForwards <= 1.0;
        if (!staysOnThePitch) {
            throw new IllegalArgumentException("choreography parameter " + posture + " must keep the forwards on the "
                    + "pitch: defence highest, midfield gap and forward gap add up to " + highestForwards);
        }
    }

    private static void requireDistanceFitsBehindTheLastLine(double distance, LineSlide defenceSlide) {
        double room = 1.0 - defenceSlide.highest();
        if (distance > room) {
            throw new IllegalArgumentException("choreography parameter forwardsDistanceFromLastLine " + distance
                    + " must not exceed the room left behind the highest defence line, " + room);
        }
    }

    public record Posture(double width, double defenceDrop, double midfieldGap, double forwardGap) {

        public Posture {
            requireWidth("posture.width", width);
            requireWithin("posture.defenceDrop", defenceDrop, 0.0, 1.0);
            requireWithin("posture.midfieldGap", midfieldGap, 0.0, 1.0);
            requireWithin("posture.forwardGap", forwardGap, 0.0, 1.0);
        }
    }

    public record SectorHeights(double goalkeeper, double defenders, double midfielders, double forwards) {

        public SectorHeights {
            requireWithin("sectorHeights.goalkeeper", goalkeeper, 0.0, 1.0);
            requireWithin("sectorHeights.defenders", defenders, 0.0, 1.0);
            requireWithin("sectorHeights.midfielders", midfielders, 0.0, 1.0);
            requireWithin("sectorHeights.forwards", forwards, 0.0, 1.0);
        }

        public double heightOf(Role sector) {
            return switch (sector) {
                case GOALKEEPER -> goalkeeper;
                case DEFENDER -> defenders;
                case MIDFIELDER -> midfielders;
                case FORWARD -> forwards;
            };
        }

        public SectorHeights withForwards(double newForwards) {
            return new SectorHeights(goalkeeper, defenders, midfielders, newForwards);
        }
    }

    public record LineSlide(double base, double slope, double lowest, double highest) {

        public LineSlide {
            requireWithin("lineSlide.base", base, 0.0, 1.0);
            requireWithin("lineSlide.slope", slope, 0.0, 1.0);
            requireWithin("lineSlide.lowest", lowest, 0.0, 1.0);
            requireWithin("lineSlide.highest", highest, 0.0, 1.0);
            requireLowestNotAboveHighest(lowest, highest);
        }

        public double heightAt(double progress, double drop) {
            double slidingHeight = base + slope * progress - drop;
            double notAboveTheHighest = Math.min(highest, slidingHeight);
            return Math.max(lowest, notAboveTheHighest);
        }

        private static void requireLowestNotAboveHighest(double lowest, double highest) {
            if (lowest > highest) {
                throw new IllegalArgumentException("choreography parameter lineSlide.lowest " + lowest
                        + " must not be above lineSlide.highest " + highest);
            }
        }
    }

    public record Offset(double lateral, double ahead) {

        public Offset {
            requireWithin("offset.lateral", lateral, 0.0, 1.0);
            requireWithin("offset.ahead", ahead, 0.0, 1.0);
        }
    }

    public record SpecialPoints(
            PitchPoint goalMouth,
            PitchPoint wideOfGoal,
            PitchPoint cornerFlag,
            PitchPoint boxCentre,
            PitchPoint savedBall) {

        public SpecialPoints {
            requireNotNull("specialPoints.goalMouth", goalMouth);
            requireNotNull("specialPoints.wideOfGoal", wideOfGoal);
            requireNotNull("specialPoints.cornerFlag", cornerFlag);
            requireNotNull("specialPoints.boxCentre", boxCentre);
            requireNotNull("specialPoints.savedBall", savedBall);
        }
    }
}
