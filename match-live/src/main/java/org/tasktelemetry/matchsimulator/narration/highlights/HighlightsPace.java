package org.tasktelemetry.matchsimulator.narration.highlights;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class HighlightsPace {

    private final HighlightsConfig config;
    private Duration pendingPause;

    public HighlightsPace(HighlightsConfig config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    public List<HighlightBeat> beatsOf(NarratedSegment segment) {
        List<HighlightBeat> pauseBeats = releasePendingPause();
        List<HighlightBeat> beats = new ArrayList<>(pauseBeats);
        List<HighlightBeat> segmentBeats = switch (segment) {
            case NarratedSegment.Frame frame -> beatsOfFrame(frame);
            case NarratedSegment.Stop stop -> beatsOfStop(stop);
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
            List<HighlightBeat> lineBeats = beatsOfLine(line, stop);
            beats.addAll(lineBeats);
        }
        pendingPause = config.resumePause();
        return beats;
    }

    private List<HighlightBeat> beatsOfLine(NarratedLine line, NarratedSegment.Stop stop) {
        Duration pauseBeforeLine = pauseBefore(line, stop.containsChance());
        HighlightBeat waitBefore = new HighlightBeat.Wait(pauseBeforeLine);
        HighlightBeat show = new HighlightBeat.Show(line.fieldLine(), line.view(), line.text());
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
}
