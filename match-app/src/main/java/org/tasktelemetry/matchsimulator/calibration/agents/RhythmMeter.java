package org.tasktelemetry.matchsimulator.calibration.agents;

import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.number;
import static org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.percent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.PassTally;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Outcome;
import org.tasktelemetry.matchsimulator.calibration.agents.EngineComparisonReport.Row;
import org.tasktelemetry.matchsimulator.calibration.agents.FrameSequence.Interval;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.engine.motion.MotionListener;
import org.tasktelemetry.matchsimulator.engine.motion.PlayerSpot;

final class RhythmMeter implements MotionListener {

    private static final String CRITERION = "24";
    private static final double PRESSURE_RADIUS = 3;
    private static final double MINIMUM_PASSES = 348;
    private static final double MAXIMUM_PASSES = 637;

    private final FrameSequence sequence = new FrameSequence();
    private long carriedMillis;
    private long pressedMillis;

    record Tally(List<PassTally> teamMatches, int ballsWon, int playersBeaten, long carriedMillis,
            long pressedMillis) {

        Tally {
            teamMatches = List.copyOf(teamMatches);
        }

        Tally plus(Tally other) {
            List<PassTally> both = new ArrayList<>(teamMatches);
            both.addAll(other.teamMatches);
            return new Tally(both, ballsWon + other.ballsWon, playersBeaten + other.playersBeaten,
                    carriedMillis + other.carriedMillis, pressedMillis + other.pressedMillis);
        }

        double medianAttempted() {
            List<Integer> attempted = teamMatches.stream()
                    .map(PassTally::attempted)
                    .sorted()
                    .toList();
            int size = attempted.size();
            int lower = attempted.get((size - 1) / 2);
            int upper = attempted.get(size / 2);
            return (lower + upper) / 2.0;
        }

        List<Row> rows() {
            double matches = teamMatches.size() / 2.0;
            double median = medianAttempted();
            PassTally all = teamMatches.stream()
                    .reduce(PassTally::plus)
                    .orElseThrow();
            boolean passed = median >= MINIMUM_PASSES && median <= MAXIMUM_PASSES;
            String medianText = number(median, 0);
            Outcome outcome = Outcome.of(passed);
            Row passes = new Row(CRITERION, "mediana dei passaggi tentati per squadra", "fra 348 e 637", medianText,
                    outcome);
            double share = all.completionShare();
            String completion = percent(share);
            Row completed = Row.info(CRITERION, "passaggi riusciti (dato reale 76,7%, forbice 70-83%)", completion);
            String contests = number((ballsWon + playersBeaten) / matches, 1) + " (palla vinta "
                    + number(ballsWon / matches, 1) + ", uomo saltato " + number(playersBeaten / matches, 1) + ")";
            Row contestsRow = Row.info(CRITERION, "contrasti a partita", contests);
            double pressedShare = carriedMillis == 0 ? 0 : (double) pressedMillis / carriedMillis;
            String pressed = percent(pressedShare);
            Row pressure = Row.info(CRITERION, "tempo del portatore con un avversario entro 3 m", pressed);
            return List.of(passes, completed, contestsRow, pressure);
        }
    }

    @Override
    public void frameRecorded(MotionFrame frame) {
        sequence.advance(frame).ifPresent(this::observe);
    }

    Tally tally(List<MatchEvent> events) {
        Objects.requireNonNull(events, "events must not be null");
        PassTally home = PassTally.of(events, MatchSide.HOME);
        PassTally away = PassTally.of(events, MatchSide.AWAY);
        List<PassTally> teamMatches = List.of(home, away);
        int ballsWon = countOf(events, EventType.TACKLE);
        int playersBeaten = countOf(events, EventType.DRIBBLE_COMPLETED);
        return new Tally(teamMatches, ballsWon, playersBeaten, carriedMillis, pressedMillis);
    }

    private void observe(Interval interval) {
        PlayerSpot carrier = interval.to().ball().carrier().orElse(null);
        if (!interval.isInPlay() || carrier == null) {
            return;
        }
        carriedMillis += interval.millis();
        if (interval.isAnyOpponentWithin(carrier, PRESSURE_RADIUS)) {
            pressedMillis += interval.millis();
        }
    }

    private int countOf(List<MatchEvent> events, EventType type) {
        return (int) events.stream()
                .filter(event -> event.type() == type)
                .count();
    }
}
