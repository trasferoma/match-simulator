package org.tasktelemetry.matchsimulator.narration.quick;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.narration.PitchView;

public record QuickStop(QuickStopReason reason, String title, PitchView view, List<String> lines) {

    public QuickStop {
        Objects.requireNonNull(reason, "reason must not be null");
        Objects.requireNonNull(title, "title must not be null");
        Objects.requireNonNull(view, "view must not be null");
        Objects.requireNonNull(lines, "lines must not be null");
        lines = List.copyOf(lines);
    }
}
