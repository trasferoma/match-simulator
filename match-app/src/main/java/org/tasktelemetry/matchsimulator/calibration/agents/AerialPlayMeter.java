package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.number;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Outcome;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.motion.MotionListener;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

final class AerialPlayMeter implements MotionListener {

    private static final String CRITERION = "20";
    private static final double HEAD_HEIGHT = 2.4;
    private static final double MINIMUM_CROSSES = 10;
    private static final double MINIMUM_HIGH_BALLS = 20;

    private final MatchSummaryCalculator summaryCalculator = new MatchSummaryCalculator();
    private boolean overHeads;
    private int highBalls;

    record Tally(int matches, int crosses, int highBalls) {

        Tally plus(Tally other) {
            return new Tally(matches + other.matches, crosses + other.crosses, highBalls + other.highBalls);
        }

        List<Row> rows() {
            double crossesPerMatch = (double) crosses / matches;
            double highBallsPerMatch = (double) highBalls / matches;
            String crossesText = number(crossesPerMatch, 1);
            String highBallsText = number(highBallsPerMatch, 1);
            Outcome crossesOutcome = Outcome.of(crossesPerMatch >= MINIMUM_CROSSES);
            Outcome highBallsOutcome = Outcome.of(highBallsPerMatch >= MINIMUM_HIGH_BALLS);
            Row crossesRow = new Row(CRITERION, "cross su azione a partita", ">= 10", crossesText, crossesOutcome);
            Row highBallsRow = new Row(CRITERION, "palle oltre i 2,4 m a partita", ">= 20", highBallsText,
                    highBallsOutcome);
            return List.of(crossesRow, highBallsRow);
        }
    }

    @Override
    public void frameRecorded(MotionFrame frame) {
        boolean isOverHeads = frame.ball().height() > HEAD_HEIGHT;
        if (isOverHeads && !overHeads) {
            highBalls++;
        }
        overHeads = isOverHeads;
    }

    Tally tally(List<MatchEvent> events) {
        Objects.requireNonNull(events, "events must not be null");
        MatchSummary summary = summaryCalculator.summarize(events);
        int homeCrosses = summary.home().contour().crosses();
        int awayCrosses = summary.away().contour().crosses();
        return new Tally(1, homeCrosses + awayCrosses, highBalls);
    }
}
