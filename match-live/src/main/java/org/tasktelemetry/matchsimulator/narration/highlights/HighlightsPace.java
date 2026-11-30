package org.tasktelemetry.matchsimulator.narration.highlights;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.narration.field.FieldPace;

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
        List<HighlightBeat> beats = new ArrayList<>();
        HighlightBeat fieldShow = HighlightBeat.Show.field(stop.fieldLine(), stop.view());
        beats.add(fieldShow);
        for (NarratedLine line : stop.lines()) {
            Duration pauseBeforeLine = pauseBefore(line, stop.containsChance());
            List<HighlightBeat> lineBeats = beatsOfLine(line, pauseBeforeLine);
            beats.addAll(lineBeats);
        }
        pendingPause = config.resumePause();
        return beats;
    }

    private List<HighlightBeat> beatsOfReplayStop(NarratedSegment.ReplayStop stop) {
        return switch (replayMode) {
            case SKIPPED -> beatsOfStopWithoutReplay(stop);
            case PLAYED -> beatsOfStopWithReplay(stop);
        };
    }

    private List<HighlightBeat> beatsOfStopWithoutReplay(NarratedSegment.ReplayStop stop) {
        List<HighlightBeat> beats = new ArrayList<>();
        HighlightBeat fieldShow = HighlightBeat.Show.field(stop.fieldLine(), stop.view());
        beats.add(fieldShow);
        List<NarratedLine> lines = stop.lines();
        List<HighlightBeat> lineBeats = beatsOfChanceLines(lines);
        beats.addAll(lineBeats);
        pendingPause = config.resumePause();
        return beats;
    }

    private List<HighlightBeat> beatsOfStopWithReplay(NarratedSegment.ReplayStop stop) {
        List<HighlightBeat> beats = new ArrayList<>();
        List<HighlightBeat> beatsBefore = beatsOfLinesBeforeReplay(stop);
        List<HighlightBeat> replayBeats = beatsOfReplay(stop);
        List<HighlightBeat> beatsAfter = beatsOfChanceLines(stop.linesAfter());
        beats.addAll(beatsBefore);
        beats.addAll(replayBeats);
        beats.addAll(beatsAfter);
        pendingPause = config.resumePause();
        return beats;
    }

    private List<HighlightBeat> beatsOfLinesBeforeReplay(NarratedSegment.ReplayStop stop) {
        if (stop.linesBefore().isEmpty()) {
            return List.of();
        }
        List<HighlightBeat> beats = new ArrayList<>();
        HighlightBeat fieldShow = HighlightBeat.Show.field(stop.fieldLine(), stop.view());
        beats.add(fieldShow);
        List<HighlightBeat> lineBeats = beatsOfChanceLines(stop.linesBefore());
        beats.addAll(lineBeats);
        return beats;
    }

    private List<HighlightBeat> beatsOfReplay(NarratedSegment.ReplayStop stop) {
        List<HighlightBeat> openingBeats = beatsOfReplayOpening(stop);
        List<HighlightBeat> stepBeats = beatsOfReplaySteps(stop.steps());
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

    private List<HighlightBeat> beatsOfReplaySteps(List<NarratedSegment.ReplayStep> steps) {
        List<HighlightBeat> beats = new ArrayList<>();
        int closingIndex = steps.size() - 1;
        for (NarratedSegment.ReplayStep step : steps.subList(0, closingIndex)) {
            List<HighlightBeat> stepBeats = beatsOfStep(step, fieldPace.replayStepPause());
            beats.addAll(stepBeats);
        }
        NarratedSegment.ReplayStep closingStep = steps.get(closingIndex);
        List<HighlightBeat> closingBeats = beatsOfStep(closingStep, fieldPace.afterChancePause());
        beats.addAll(closingBeats);
        return beats;
    }

    private List<HighlightBeat> beatsOfStep(NarratedSegment.ReplayStep step, Duration pauseAfterEvent) {
        List<HighlightBeat> beats = new ArrayList<>();
        List<NarratedLine> lines = step.lines();
        if (step.isNarrated()) {
            NarratedLine eventLine = lines.get(0);
            HighlightBeat eventShow = showOf(eventLine);
            beats.add(eventShow);
        }
        Duration moveDuration = durationOf(step.movement());
        HighlightBeat move = new HighlightBeat.FieldMove(step.scene(), moveDuration);
        beats.add(move);
        if (step.isNarrated()) {
            List<HighlightBeat> afterTheMove = beatsAfterTheMove(lines, pauseAfterEvent);
            beats.addAll(afterTheMove);
        }
        return beats;
    }

    private List<HighlightBeat> beatsAfterTheMove(List<NarratedLine> stepLines, Duration pauseAfterEvent) {
        List<HighlightBeat> beats = new ArrayList<>();
        for (NarratedLine contextLine : stepLines.subList(1, stepLines.size())) {
            HighlightBeat contextShow = showOf(contextLine);
            beats.add(contextShow);
        }
        Duration pauseAfterStep = pauseAfter(stepLines, pauseAfterEvent);
        HighlightBeat waitAfterStep = new HighlightBeat.Wait(pauseAfterStep);
        beats.add(waitAfterStep);
        return beats;
    }

    private HighlightBeat showOf(NarratedLine line) {
        return new HighlightBeat.Show(line.fieldLine(), line.view(), line.text());
    }

    private Duration durationOf(NarratedSegment.ReplayMovement movement) {
        return switch (movement) {
            case PACED -> fieldPace.replayEventMove();
            case INSTANT -> Duration.ZERO;
        };
    }

    private Duration pauseAfter(List<NarratedLine> stepLines, Duration pauseAfterEvent) {
        boolean isGoal = stepLines.stream().anyMatch(line -> line.pause() == LinePause.GOAL_LINE);
        return isGoal ? config.afterGoalPause() : pauseAfterEvent;
    }

    private List<HighlightBeat> beatsOfChanceLines(List<NarratedLine> lines) {
        List<HighlightBeat> beats = new ArrayList<>();
        for (NarratedLine line : lines) {
            Duration pauseBeforeLine = pauseBefore(line, IN_A_CHANCE_STOP);
            List<HighlightBeat> lineBeats = beatsOfLine(line, pauseBeforeLine);
            beats.addAll(lineBeats);
        }
        return beats;
    }

    private List<HighlightBeat> beatsOfLine(NarratedLine line, Duration pauseBeforeLine) {
        HighlightBeat waitBefore = new HighlightBeat.Wait(pauseBeforeLine);
        HighlightBeat show = showOf(line);
        if (line.pause() == LinePause.GOAL_LINE) {
            HighlightBeat waitAfterGoal = new HighlightBeat.Wait(config.afterGoalPause());
            return List.of(waitBefore, show, waitAfterGoal);
        }
        return List.of(waitBefore, show);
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
}
