package org.tasktelemetry.matchsimulator.narration.topview;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.motion.MotionFrame;
import org.tasktelemetry.matchsimulator.narration.PitchView;

public record MotionSegment(List<MotionFrame> frames, PitchView viewAfter, List<String> linesAfter,
        Duration pauseAfter) {

    public MotionSegment {
        Objects.requireNonNull(viewAfter, "view after the segment must not be null");
        Objects.requireNonNull(pauseAfter, "pause after the segment must not be null");
        frames = List.copyOf(frames);
        linesAfter = List.copyOf(linesAfter);
    }
}
