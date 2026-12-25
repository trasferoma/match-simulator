package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.List;
import java.util.Objects;

public record RestartConfig(Waits waits, Movement movement, Spots spots, KickOff kickOff, GoalKick goalKick,
        SetPiece setPiece, FreeKick freeKick, Penalty penalty, ThrowIn throwIn, Shape shape, CelebrationConfig celebration) {

    public RestartConfig {
        Objects.requireNonNull(waits, "restart waits must not be null");
        Objects.requireNonNull(movement, "restart movement must not be null");
        Objects.requireNonNull(spots, "restart spots must not be null");
        Objects.requireNonNull(kickOff, "kick-off layout must not be null");
        Objects.requireNonNull(goalKick, "goal kick layout must not be null");
        Objects.requireNonNull(setPiece, "set piece layout must not be null");
        Objects.requireNonNull(freeKick, "free kick layout must not be null");
        Objects.requireNonNull(penalty, "penalty layout must not be null");
        Objects.requireNonNull(throwIn, "throw-in layout must not be null");
        Objects.requireNonNull(shape, "restart shape must not be null");
        Objects.requireNonNull(celebration, "goal celebration must not be null");
        if (celebration.steps() > waits.afterGoal().minimumSteps()) {
            throw new IllegalArgumentException("a celebration must end within the shortest wait after a goal, lasts "
                    + celebration.steps() + " steps");
        }
    }

    public record Wait(int minimumSteps, int maximumSteps) {

        public Wait {
            if (minimumSteps < 0 || maximumSteps < minimumSteps) {
                throw new IllegalArgumentException("a wait needs 0 <= minimum <= maximum, were " + minimumSteps
                        + " and " + maximumSteps);
            }
        }
    }

    public record Waits(Wait kickOff, Wait afterGoal, Wait throwIn, Wait goalKick, Wait corner, Wait freeKick,
            Wait penalty) {
    }

    public record Movement(double runSpeedShare, double arrivalDistance, double takingDistance) {
    }

    public record Spots(double lineInset, double goalKickDepth, double goalKickOffCentre, double penaltyDepth,
            double opponentDistance) {
    }

    public record Spot(double depthToGoalLine, double offCentre) {
    }

    public record KickOff(double depth, double span, double widthShare, double companionBack,
            double companionAside) {
    }

    public record GoalKick(double depth, double span, double widthShare, double opponentDepth, double opponentSpan,
            double opponentWidthShare) {
    }

    public record SetPiece(int attackersBack, double backDepth, double backSpread, double outletDepth,
            double keeperDepth, List<Spot> cornerAttack, List<Spot> cornerDefence, List<Spot> freeKickAttack,
            List<Spot> freeKickDefence) {

        public SetPiece {
            cornerAttack = List.copyOf(cornerAttack);
            cornerDefence = List.copyOf(cornerDefence);
            freeKickAttack = List.copyOf(freeKickAttack);
            freeKickDefence = List.copyOf(freeKickDefence);
        }
    }

    public record FreeKick(double nearGoalDistance, int wallMen, double wallSpacing, double shootingDistance,
            double shootingWidth, double directShare, double crossDistance, double onsideMargin) {
    }

    public record Penalty(double attackersDepth, double defendersDepth, double spacing) {
    }

    public record ThrowIn(double ahead, double aheadInside, double behind, double behindInside,
            double opponentDistance) {
    }

    public record Shape(double restartingPivot, double defendingPivot, double span, double widthShare,
            double ballFollow, double margin) {
    }

    public static RestartConfig defaults() {
        Waits waits = defaultWaits();
        Movement movement = new Movement(0.8, 1.5, 0.3);
        Spots spots = new Spots(0.5, 5.5, 9.16, 11, 9.15);
        KickOff kickOff = new KickOff(22, 24, 0.8, 1, 3);
        GoalKick goalKick = new GoalKick(22, 36, 0.95, 30, 45, 0.8);
        SetPiece setPiece = defaultSetPiece();
        FreeKick freeKick = new FreeKick(32, 3, 0.8, 30, 18, 0.5, 35, 0.5);
        Penalty penalty = new Penalty(21, 22.5, 3);
        ThrowIn throwIn = new ThrowIn(6, 5, 6, 4, 2);
        Shape shape = new Shape(0.4, 0.75, 40, 0.7, 0.35, 1);
        CelebrationConfig celebration = CelebrationConfig.defaults();
        return new RestartConfig(waits, movement, spots, kickOff, goalKick, setPiece, freeKick, penalty, throwIn,
                shape, celebration);
    }

    private static Waits defaultWaits() {
        Wait kickOff = new Wait(40, 80);
        Wait afterGoal = new Wait(200, 300);
        Wait throwIn = new Wait(50, 70);
        Wait goalKick = new Wait(90, 120);
        Wait corner = new Wait(120, 150);
        Wait freeKick = new Wait(90, 120);
        Wait penalty = new Wait(200, 230);
        return new Waits(kickOff, afterGoal, throwIn, goalKick, corner, freeKick, penalty);
    }

    private static SetPiece defaultSetPiece() {
        List<Spot> cornerAttack = List.of(new Spot(6, -3), new Spot(6, 3), new Spot(9, -7), new Spot(9, 0),
                new Spot(11, 6), new Spot(13, -2), new Spot(17, 4));
        List<Spot> cornerDefence = List.of(new Spot(2, -3), new Spot(3, 3.5), new Spot(5, -6), new Spot(5, 0),
                new Spot(6, 7), new Spot(8, -3), new Spot(9, 3), new Spot(12, 0), new Spot(16, -6));
        List<Spot> freeKickAttack = List.of(new Spot(12, -6), new Spot(12, 2), new Spot(13, 6), new Spot(14, -2),
                new Spot(16, 9), new Spot(19, -9), new Spot(21, 0));
        List<Spot> freeKickDefence = List.of(new Spot(11, -6), new Spot(11, -2), new Spot(11, 2),
                new Spot(11, 6), new Spot(8, 0), new Spot(15, -4), new Spot(18, 5));
        return new SetPiece(2, 48, 10, 45, 1, cornerAttack, cornerDefence, freeKickAttack, freeKickDefence);
    }
}
