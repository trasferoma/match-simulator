package org.tasktelemetry.matchsimulator.narration.highlights;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.narration.field.FieldPace;
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;
import org.tasktelemetry.matchsimulator.narration.field.SetPiecePreparation;

public final class HighlightsPace {

    private static final FieldPace DEFAULT_FIELD_PACE = FieldPace.defaults();
    private static final boolean IN_A_CHANCE_STOP = true;

    private final HighlightsConfig config;
    private final FieldPace fieldPace;
    private final ReplayMode replayMode;
    private Duration pendingPause;

    public HighlightsPace(HighlightsConfig config) {
        this(config, DEFAULT_FIELD_PACE, ReplayMode.SKIPPED);
    }

    private HighlightsPace(HighlightsConfig config, FieldPace fieldPace, ReplayMode replayMode) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.fieldPace = Objects.requireNonNull(fieldPace, "field pace must not be null");
        this.replayMode = replayMode;
    }

    public static HighlightsPace withReplays(HighlightsConfig config) {
        return withReplays(config, DEFAULT_FIELD_PACE);
    }

    public static HighlightsPace withReplays(HighlightsConfig config, FieldPace fieldPace) {
        return new HighlightsPace(config, fieldPace, ReplayMode.PLAYED);
    }

    public List<HighlightBeat> beatsOf(NarratedSegment segment) {
        List<HighlightBeat> pauseBeats = releasePendingPause();
        List<HighlightBeat> beats = new ArrayList<>(pauseBeats);
        List<HighlightBeat> segmentBeats = switch (segment) {
            case NarratedSegment.Frame frame -> beatsOfFrame(frame);
            case NarratedSegment.Stop stop -> beatsOfStop(stop);
            case NarratedSegment.ReplayStop replayStop -> beatsOfReplayStop(replayStop);
        };
        beats.addAll(segmentBeats);
        return List.copyOf(beats);
    }

    public void forgetPendingPause() {
        pendingPause = null;
    }

    private List<HighlightBeat> releasePendingPause() {
        if (pendingPause == null) {
            return List.of();
        }
        HighlightBeat pause = new HighlightBeat.Wait(pendingPause);
        pendingPause = null;
        return List.of(pause);
    }

    private List<HighlightBeat> beatsOfFrame(NarratedSegment.Frame frame) {
        HighlightBeat show = HighlightBeat.Show.field(frame.line(), frame.view());
        pendingPause = config.framePause();
        return List.of(show);
    }

    private List<HighlightBeat> beatsOfStop(NarratedSegment.Stop stop) {
        LineSequence lines = new LineSequence(stop.lines());
        HighlightBeat fieldShow = HighlightBeat.Show.field(stop.fieldLine(), stop.view());
        return beatsOfUnplayedStop(fieldShow, lines, stop.containsChance());
    }

    private List<HighlightBeat> beatsOfReplayStop(NarratedSegment.ReplayStop stop) {
        return switch (replayMode) {
            case SKIPPED -> beatsOfStopWithoutReplay(stop);
            case PLAYED -> beatsOfStopWithReplay(stop);
        };
    }

    private List<HighlightBeat> beatsOfStopWithoutReplay(NarratedSegment.ReplayStop stop) {
        HighlightBeat fieldShow = HighlightBeat.Show.field(stop.fieldLine(), stop.view());
        LineSequence lines = LineSequence.ofReplay(stop);
        return beatsOfUnplayedStop(fieldShow, lines, IN_A_CHANCE_STOP);
    }

    private List<HighlightBeat> beatsOfUnplayedStop(HighlightBeat fieldShow, LineSequence lines,
            boolean containsChance) {
        List<HighlightBeat> beats = new ArrayList<>();
        beats.add(fieldShow);
        int lineCount = lines.remaining();
        List<HighlightBeat> lineBeats = beatsOfLines(lines, lineCount, containsChance);
        beats.addAll(lineBeats);
        rememberResumePause(lines);
        return beats;
    }

    private List<HighlightBeat> beatsOfStopWithReplay(NarratedSegment.ReplayStop stop) {
        LineSequence lines = LineSequence.ofReplay(stop);
        List<HighlightBeat> beats = new ArrayList<>();
        List<HighlightBeat> beatsBefore = beatsOfLinesBeforeReplay(stop, lines);
        List<HighlightBeat> replayBeats = beatsOfReplay(stop, lines);
        int linesAfterReplay = stop.linesAfter().size();
        List<HighlightBeat> beatsAfter = beatsOfLines(lines, linesAfterReplay, IN_A_CHANCE_STOP);
        beats.addAll(beatsBefore);
        beats.addAll(replayBeats);
        beats.addAll(beatsAfter);
        rememberResumePause(lines);
        return beats;
    }

    private void rememberResumePause(LineSequence lines) {
        if (!lines.previousEndedInjuryGroup()) {
            pendingPause = config.resumePause();
        }
    }

    private List<HighlightBeat> beatsOfLinesBeforeReplay(NarratedSegment.ReplayStop stop, LineSequence lines) {
        if (stop.linesBefore().isEmpty()) {
            return List.of();
        }
        List<HighlightBeat> beats = new ArrayList<>();
        HighlightBeat fieldShow = HighlightBeat.Show.field(stop.fieldLine(), stop.view());
        beats.add(fieldShow);
        int linesBeforeReplay = stop.linesBefore().size();
        List<HighlightBeat> lineBeats = beatsOfLines(lines, linesBeforeReplay, IN_A_CHANCE_STOP);
        beats.addAll(lineBeats);
        return beats;
    }

    private List<HighlightBeat> beatsOfReplay(NarratedSegment.ReplayStop stop, LineSequence lines) {
        List<HighlightBeat> openingBeats = beatsOfReplayOpening(stop);
        List<HighlightBeat> stepBeats = beatsOfReplaySteps(stop.steps(), lines);
        HighlightBeat fieldHidden = new HighlightBeat.FieldHidden();
        List<HighlightBeat> beats = new ArrayList<>(openingBeats);
        beats.addAll(stepBeats);
        beats.add(fieldHidden);
        return beats;
    }

    private List<HighlightBeat> beatsOfReplayOpening(NarratedSegment.ReplayStop stop) {
        HighlightBeat fieldShown = new HighlightBeat.FieldShown(stop.openingScene());
        HighlightBeat openingWait = new HighlightBeat.Wait(fieldPace.replayOpeningPause());
        return List.of(fieldShown, openingWait);
    }

    private List<HighlightBeat> beatsOfReplaySteps(List<NarratedSegment.ReplayStep> steps, LineSequence lines) {
        List<HighlightBeat> beats = new ArrayList<>();
        int closingIndex = steps.size() - 1;
        for (NarratedSegment.ReplayStep step : steps.subList(0, closingIndex)) {
            List<HighlightBeat> stepBeats = beatsOfStep(step, fieldPace.replayStepPause(), lines);
            beats.addAll(stepBeats);
        }
        NarratedSegment.ReplayStep closingStep = steps.get(closingIndex);
        List<HighlightBeat> closingBeats = beatsOfStep(closingStep, fieldPace.afterChancePause(), lines);
        beats.addAll(closingBeats);
        return beats;
    }

    private List<HighlightBeat> beatsOfStep(NarratedSegment.ReplayStep step, Duration pauseAfterEvent,
            LineSequence sequence) {
        List<HighlightBeat> preparationBeats = beatsOfPreparation(step);
        List<HighlightBeat> beats = new ArrayList<>(preparationBeats);
        List<NarratedLine> lines = step.lines();
        if (step.isNarrated()) {
            TimedLine eventLine = sequence.next();
            HighlightBeat eventShow = showOf(eventLine.line());
            beats.add(eventShow);
        }
        Duration moveDuration = durationOf(step.movement());
        HighlightBeat move = new HighlightBeat.FieldMove(step.scene(), moveDuration);
        beats.add(move);
        if (!step.isNarrated()) {
            sequence.next();
            return beats;
        }
        if (step.hasScoreUpdate()) {
            HighlightBeat scoreUpdate = showOf(step.closingScoreUpdate());
            beats.add(scoreUpdate);
        }
        List<HighlightBeat> afterTheMove = beatsAfterTheMove(lines, pauseAfterEvent, sequence);
        beats.addAll(afterTheMove);
        return beats;
    }

    private List<HighlightBeat> beatsOfPreparation(NarratedSegment.ReplayStep step) {
        if (!step.hasPreparation()) {
            return List.of();
        }
        SetPiecePreparation preparation = step.preparation();
        PitchScene preparedScene = preparation.scene();
        Duration moveDuration = fieldPace.replayEventMove();
        HighlightBeat moveToPosition = new HighlightBeat.FieldMove(preparedScene, moveDuration);
        if (!preparation.decisive()) {
            return List.of(moveToPosition);
        }
        Duration hold = config.setPiecePause();
        HighlightBeat holdThePosition = new HighlightBeat.Wait(hold);
        return List.of(moveToPosition, holdThePosition);
    }

    private List<HighlightBeat> beatsAfterTheMove(List<NarratedLine> stepLines, Duration pauseAfterEvent,
            LineSequence sequence) {
        List<HighlightBeat> beats = new ArrayList<>();
        for (int index = 1; index < stepLines.size(); index++) {
            TimedLine contextLine = sequence.next();
            HighlightBeat contextShow = showOf(contextLine.line());
            beats.add(contextShow);
        }
        Duration pauseAfterStep = pauseAfter(stepLines, pauseAfterEvent, sequence.previousEndedInjuryGroup());
        HighlightBeat waitAfterStep = new HighlightBeat.Wait(pauseAfterStep);
        beats.add(waitAfterStep);
        return beats;
    }

    private HighlightBeat showOf(NarratedLine line) {
        return new HighlightBeat.Show(line.fieldLine(), line.view(), line.text());
    }

    private HighlightBeat showOf(NarratedSegment.ScoreUpdate update) {
        return HighlightBeat.Show.field(update.fieldLine(), update.view());
    }

    private Duration durationOf(NarratedSegment.ReplayMovement movement) {
        return switch (movement) {
            case PACED -> fieldPace.replayEventMove();
            case INSTANT -> Duration.ZERO;
        };
    }

    private Duration pauseAfter(List<NarratedLine> stepLines, Duration pauseAfterEvent,
            boolean endsInjuryGroup) {
        boolean isGoal = stepLines.stream().anyMatch(line -> line.pause() == LinePause.GOAL_LINE);
        if (isGoal) {
            return config.afterGoalPause();
        }
        return endsInjuryGroup ? config.userInjuryPause() : pauseAfterEvent;
    }

    private List<HighlightBeat> beatsOfLines(LineSequence lines, int count, boolean containsChance) {
        List<HighlightBeat> beats = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            TimedLine line = lines.next();
            if (line.line() == null) {
                continue;
            }
            Duration pauseBeforeLine = pauseBefore(line.line(), containsChance);
            List<HighlightBeat> lineBeats = beatsOfLine(line, pauseBeforeLine);
            beats.addAll(lineBeats);
        }
        return beats;
    }

    private List<HighlightBeat> beatsOfLine(TimedLine line, Duration pauseBeforeLine) {
        List<HighlightBeat> beats = new ArrayList<>();
        if (!line.followsInjuryGroup()) {
            HighlightBeat waitBefore = new HighlightBeat.Wait(pauseBeforeLine);
            beats.add(waitBefore);
        }
        HighlightBeat show = showOf(line.line());
        beats.add(show);
        if (line.line().pause() == LinePause.GOAL_LINE) {
            HighlightBeat afterGoal = new HighlightBeat.Wait(config.afterGoalPause());
            beats.add(afterGoal);
        }
        if (line.endsInjuryGroup()) {
            HighlightBeat afterInjury = new HighlightBeat.Wait(config.userInjuryPause());
            beats.add(afterInjury);
        }
        return beats;
    }

    private Duration pauseBefore(NarratedLine line, boolean stopContainsChance) {
        return switch (line.pause()) {
            case EVENT_LINE -> config.eventLinePause();
            case CHANCE_LINE -> config.chanceLinePause();
            case GOAL_LINE, GOAL_CONTEXT_LINE -> stopContainsChance ? config.chanceLinePause()
                    : config.eventLinePause();
        };
    }

    private enum ReplayMode {
        SKIPPED,
        PLAYED
    }

    private record TimedLine(NarratedLine line, boolean followsInjuryGroup, boolean endsInjuryGroup) {
    }

    private static final class LineSequence {

        private final List<NarratedLine> lines;
        private int position;
        private boolean previousEndedInjuryGroup;

        private LineSequence(List<NarratedLine> lines) {
            this.lines = lines;
        }

        static LineSequence ofReplay(NarratedSegment.ReplayStop stop) {
            List<NarratedLine> lines = new ArrayList<>(stop.linesBefore());
            for (NarratedSegment.ReplayStep step : stop.steps()) {
                if (step.isNarrated()) {
                    lines.addAll(step.lines());
                } else {
                    lines.add(null);
                }
            }
            lines.addAll(stop.linesAfter());
            return new LineSequence(lines);
        }

        TimedLine next() {
            NarratedLine line = lines.get(position);
            position++;
            if (line == null) {
                return new TimedLine(null, false, false);
            }
            boolean endsInjuryGroup = line.userInjuryGroup() && !nextIsInInjuryGroup();
            TimedLine timedLine = new TimedLine(line, previousEndedInjuryGroup, endsInjuryGroup);
            previousEndedInjuryGroup = endsInjuryGroup;
            return timedLine;
        }

        int remaining() {
            return lines.size() - position;
        }

        boolean previousEndedInjuryGroup() {
            return previousEndedInjuryGroup;
        }

        private boolean nextIsInInjuryGroup() {
            if (position == lines.size()) {
                return false;
            }
            NarratedLine next = lines.get(position);
            return next != null && next.userInjuryGroup();
        }
    }
}
