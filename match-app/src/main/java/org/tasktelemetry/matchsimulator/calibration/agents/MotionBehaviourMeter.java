package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.number;
import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.percent;

import java.util.List;

import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Outcome;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.calibration.agents.FrameSequence.Interval;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.motion.BallSpot;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.motion.MotionListener;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;

final class MotionBehaviourMeter implements MotionListener {

    private static final String BLOCK_CRITERION = "10";
    private static final String FLOATING_CRITERION = "19";
    private static final double MINIMUM_LENGTH = 27;
    private static final double MAXIMUM_LENGTH = 41;
    private static final double SHORT_LENGTH = 18;
    private static final double MAXIMUM_SHORT_SHARE = 0.05;
    private static final double MINIMUM_WIDTH = 35;
    private static final double MAXIMUM_WIDTH_WITH_BALL = 56;
    private static final double CROWD_RADIUS = 5;
    private static final int CROWD_MATES = 3;
    private static final double MAXIMUM_CROWD_SHARE = 0.10;
    private static final double FAR_FROM_BALL = 12;
    private static final double SLOW_FROM = 0.3;
    private static final double SLOW_TO = 2;
    private static final double MAXIMUM_SLOW_SHARE = 0.35;
    private static final double METRES_PER_KILOMETRE = 1000;

    private final FrameSequence sequence = new FrameSequence();
    private final Tally tally = new Tally();

    @Override
    public void frameRecorded(MotionFrame frame) {
        sequence.advance(frame).ifPresent(this::observe);
    }

    Tally tally() {
        return tally;
    }

    void finish() {
        tally.matches = 1;
    }

    private void observe(Interval interval) {
        addDistances(interval);
        if (!interval.isInPlay()) {
            return;
        }
        MotionFrame frame = interval.to();
        for (MatchSide side : MatchSide.values()) {
            measureShape(frame, side, interval.millis());
        }
        measureCrowding(frame, interval.millis());
        measureFloating(interval);
    }

    private void addDistances(Interval interval) {
        for (PlayerSpot spot : interval.to().players()) {
            if (!FrameSequence.isGoalkeeper(spot)) {
                double metres = interval.metresRunBy(spot);
                tally.outfieldMetres += metres;
                tally.outfieldMillis += interval.millis();
            }
        }
        tally.millis += interval.millis();
    }

    private void measureShape(MotionFrame frame, MatchSide side, long millis) {
        List<PlayerSpot> outfield = frame.players().stream()
                .filter(spot -> spot.side() == side)
                .filter(spot -> !FrameSequence.isGoalkeeper(spot))
                .toList();
        if (outfield.isEmpty()) {
            return;
        }
        double length = spanAlongLength(outfield);
        double width = spanAlongWidth(outfield);
        tally.lengths.add(length, millis);
        Histogram widths = frame.possession() == side ? tally.widthsWithBall : tally.widthsWithoutBall;
        widths.add(width, millis);
    }

    private double spanAlongLength(List<PlayerSpot> spots) {
        double rearmost = spots.stream()
                .mapToDouble(PlayerSpot::x)
                .min()
                .orElseThrow();
        double foremost = spots.stream()
                .mapToDouble(PlayerSpot::x)
                .max()
                .orElseThrow();
        return foremost - rearmost;
    }

    private double spanAlongWidth(List<PlayerSpot> spots) {
        double leftmost = spots.stream()
                .mapToDouble(PlayerSpot::y)
                .min()
                .orElseThrow();
        double rightmost = spots.stream()
                .mapToDouble(PlayerSpot::y)
                .max()
                .orElseThrow();
        return rightmost - leftmost;
    }

    private void measureCrowding(MotionFrame frame, long millis) {
        boolean crowded = frame.players().stream()
                .anyMatch(spot -> isCrowded(spot, frame.players()));
        tally.inPlayMillis += millis;
        if (crowded) {
            tally.crowdedMillis += millis;
        }
    }

    private boolean isCrowded(PlayerSpot spot, List<PlayerSpot> players) {
        long mates = players.stream()
                .filter(other -> other.side() == spot.side())
                .filter(other -> !FrameSequence.isSamePlayer(other, spot))
                .filter(other -> FrameSequence.isWithin(other, spot, CROWD_RADIUS))
                .count();
        return mates >= CROWD_MATES;
    }

    private void measureFloating(Interval interval) {
        BallSpot ball = interval.to().ball();
        for (PlayerSpot spot : interval.to().players()) {
            double distance = FrameSequence.distance(spot.x(), spot.y(), ball.x(), ball.y());
            if (FrameSequence.isGoalkeeper(spot) || distance <= FAR_FROM_BALL) {
                continue;
            }
            tally.farMillis += interval.millis();
            double speed = interval.speedOf(spot);
            if (speed >= SLOW_FROM && speed <= SLOW_TO) {
                tally.slowMillis += interval.millis();
            }
        }
    }

    static final class Tally {

        private final Histogram lengths = new Histogram();
        private final Histogram widthsWithBall = new Histogram();
        private final Histogram widthsWithoutBall = new Histogram();
        private long inPlayMillis;
        private long crowdedMillis;
        private long farMillis;
        private long slowMillis;
        private long millis;
        private int matches;
        private long outfieldMillis;
        private double outfieldMetres;

        Tally plus(Tally other) {
            Tally sum = new Tally();
            sum.include(this);
            sum.include(other);
            return sum;
        }

        double medianLength() {
            return lengths.median();
        }

        double shortShare() {
            return lengths.shareBelow(SHORT_LENGTH);
        }

        double medianWidthWithBall() {
            return widthsWithBall.median();
        }

        double medianWidthWithoutBall() {
            return widthsWithoutBall.median();
        }

        double crowdedShare() {
            return shareOf(crowdedMillis, inPlayMillis);
        }

        double slowShare() {
            return shareOf(slowMillis, farMillis);
        }

        List<Row> rows() {
            double length = medianLength();
            double shortShare = shortShare();
            double withBall = medianWidthWithBall();
            double withoutBall = medianWidthWithoutBall();
            double crowded = crowdedShare();
            double slow = slowShare();
            boolean lengthPassed = length >= MINIMUM_LENGTH && length <= MAXIMUM_LENGTH;
            boolean widthPassed = withBall >= MINIMUM_WIDTH && withBall <= MAXIMUM_WIDTH_WITH_BALL;
            String lengthText = number(length, 1) + " m";
            String withBallText = number(withBall, 1) + " m";
            String withoutBallText = number(withoutBall, 1) + " m";
            String shortText = percent(shortShare);
            String crowdedText = percent(crowded);
            String slowText = percent(slow);
            Outcome lengthOutcome = Outcome.of(lengthPassed);
            Outcome shortOutcome = Outcome.of(shortShare < MAXIMUM_SHORT_SHARE);
            Outcome withBallOutcome = Outcome.of(widthPassed);
            Outcome withoutBallOutcome = Outcome.of(withoutBall >= MINIMUM_WIDTH);
            Outcome crowdedOutcome = Outcome.of(crowded < MAXIMUM_CROWD_SHARE);
            Outcome slowOutcome = Outcome.of(slow <= MAXIMUM_SLOW_SHARE);
            String kilometres = kilometresPerPlayer();
            Row lengthRow = new Row(BLOCK_CRITERION, "lunghezza mediana del blocco", "fra 27 e 41 m", lengthText,
                    lengthOutcome);
            Row shortRow = new Row(BLOCK_CRITERION, "tempo con blocco lungo meno di 18 m", "< 5%", shortText,
                    shortOutcome);
            Row withBallRow = new Row(BLOCK_CRITERION, "larghezza mediana con palla", "fra 35 e 56 m", withBallText,
                    withBallOutcome);
            Row withoutBallRow = new Row(BLOCK_CRITERION, "larghezza mediana senza palla", ">= 35 m",
                    withoutBallText, withoutBallOutcome);
            Row crowdedRow = new Row(BLOCK_CRITERION, "tempo con un giocatore con 3 compagni entro 5 m", "< 10%",
                    crowdedText, crowdedOutcome);
            Row slowRow = new Row(FLOATING_CRITERION, "oltre 12 m dalla palla, tempo fra 0,3 e 2 m/s", "<= 35%",
                    slowText, slowOutcome);
            Row kilometresRow = Row.info(FLOATING_CRITERION, "km a giocatore di movimento a partita", kilometres);
            return List.of(lengthRow, shortRow, withBallRow, withoutBallRow, crowdedRow, slowRow, kilometresRow);
        }

        private String kilometresPerPlayer() {
            if (outfieldMillis == 0) {
                return number(0, 2);
            }
            double metresPerMilli = outfieldMetres / outfieldMillis;
            double matchMillis = (double) millis / matches;
            double kilometres = metresPerMilli * matchMillis / METRES_PER_KILOMETRE;
            return number(kilometres, 2);
        }

        private void include(Tally other) {
            lengths.include(other.lengths);
            widthsWithBall.include(other.widthsWithBall);
            widthsWithoutBall.include(other.widthsWithoutBall);
            inPlayMillis += other.inPlayMillis;
            crowdedMillis += other.crowdedMillis;
            farMillis += other.farMillis;
            slowMillis += other.slowMillis;
            millis += other.millis;
            outfieldMillis += other.outfieldMillis;
            outfieldMetres += other.outfieldMetres;
            matches += other.matches;
        }

        private static double shareOf(long part, long whole) {
            return whole == 0 ? 0 : (double) part / whole;
        }
    }

    private static final class Histogram {

        private static final double BINS_PER_METRE = 10;
        private static final int BINS = 1500;

        private final long[] millisByBin = new long[BINS];

        private void add(double metres, long millis) {
            int bin = (int) (metres * BINS_PER_METRE);
            millisByBin[Math.min(bin, BINS - 1)] += millis;
        }

        private void include(Histogram other) {
            for (int bin = 0; bin < BINS; bin++) {
                millisByBin[bin] += other.millisByBin[bin];
            }
        }

        private double median() {
            long half = (total() + 1) / 2;
            long reached = 0;
            for (int bin = 0; bin < BINS; bin++) {
                reached += millisByBin[bin];
                if (reached >= half && reached > 0) {
                    return bin / BINS_PER_METRE;
                }
            }
            return 0;
        }

        private double shareBelow(double metres) {
            long total = total();
            if (total == 0) {
                return 0;
            }
            int limit = (int) (metres * BINS_PER_METRE);
            long below = 0;
            for (int bin = 0; bin < limit; bin++) {
                below += millisByBin[bin];
            }
            return (double) below / total;
        }

        private long total() {
            long total = 0;
            for (long millis : millisByBin) {
                total += millis;
            }
            return total;
        }
    }
}
