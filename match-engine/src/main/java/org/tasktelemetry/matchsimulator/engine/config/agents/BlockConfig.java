package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.Objects;

public record BlockConfig(Size size, Line line, Balance balance, Flow flow, Placement placement, Holding holding) {

    public BlockConfig {
        Objects.requireNonNull(size, "block size must not be null");
        Objects.requireNonNull(line, "block line must not be null");
        Objects.requireNonNull(balance, "block balance must not be null");
        Objects.requireNonNull(flow, "block flow must not be null");
        Objects.requireNonNull(placement, "block placement must not be null");
        Objects.requireNonNull(holding, "spot holding must not be null");
    }

    public record Size(
            double defendingLength,
            double attackingLength,
            double minimumLength,
            double defendingWidth,
            double attackingWidth,
            double nearGoalWidth,
            double nearGoalBallDepth,
            double minimumWidth,
            double lineGapShare) {
    }

    public record Line(
            double ballFollow,
            double defendingPush,
            double attackingPush,
            double defendingBehindBall,
            double attackingBehindBall,
            double defendingMaximum,
            double attackingMaximum,
            double minimum,
            double floor,
            double goalSideMargin,
            double defendingSideShift,
            double attackingSideShift,
            double touchlineMargin) {
    }

    public record Balance(
            double referenceDepthShare,
            double defendingCompensation,
            double attackingCompensation) {
    }

    public record Flow(
            double ballPredictionSeconds,
            double possessionSmoothingSeconds,
            double depthSpeed,
            double sideSpeed,
            double resizeSpeed) {
    }

    public record Placement(
            double outletDepth,
            double goalLineMargin,
            double easeMinimumSpeed,
            double easeGain,
            double runSpeed,
            double recoveryDistance,
            double recoverySpeed) {
    }

    public record Holding(
            double leaveSpotDistance,
            double defenderLeaveSpotDistance,
            double reachedSpotDistance,
            double supportRadius,
            double repositionSpeed) {
    }

    public static BlockConfig defaults() {
        Size size = new Size(30, 33, 27, 42, 55, 38, 25, 35, 0.33);
        Line line = new Line(0.65, -6, 3, 8, 16, 46, 58, 8, 4, 2, 0.45, 0.2, 1);
        Balance balance = new Balance(0.4, 1.5, 0.7);
        Flow flow = new Flow(0.6, 1.8, 5, 4, 3);
        Placement placement = new Placement(46, 3, 0.3, 0.45, 4, 12, 6);
        Holding holding = new Holding(3, 2, 0.7, 18, 3);
        return new BlockConfig(size, line, balance, flow, placement, holding);
    }
}
