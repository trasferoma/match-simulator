package org.tasktelemetry.matchsimulator.narration.highlights;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.narration.PitchView;

public record NarratedLine(String text, LinePause pause, String fieldLine, PitchView view,
        boolean userInjuryGroup) {

    public NarratedLine(String text, LinePause pause, String fieldLine, PitchView view) {
        this(text, pause, fieldLine, view, false);
    }

    public NarratedLine {
        Objects.requireNonNull(fieldLine, "line field line must not be null");
        Objects.requireNonNull(view, "line view must not be null");
        Objects.requireNonNull(text, "line text must not be null");
        Objects.requireNonNull(pause, "line pause must not be null");
    }
}
