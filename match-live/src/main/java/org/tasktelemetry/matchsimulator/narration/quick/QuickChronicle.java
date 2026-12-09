package org.tasktelemetry.matchsimulator.narration.quick;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.narration.PitchView;

public record QuickChronicle(PitchView view, List<String> lines) {

    public QuickChronicle {
        Objects.requireNonNull(view, "view must not be null");
        Objects.requireNonNull(lines, "lines must not be null");
        lines = List.copyOf(lines);
    }
}
