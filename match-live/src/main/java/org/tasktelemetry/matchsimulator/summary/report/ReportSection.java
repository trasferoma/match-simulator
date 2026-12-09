package org.tasktelemetry.matchsimulator.summary.report;

import java.util.List;
import java.util.Objects;

public record ReportSection(String title, List<String> lines) {

    public ReportSection {
        Objects.requireNonNull(title, "title must not be null");
        Objects.requireNonNull(lines, "lines must not be null");
        lines = List.copyOf(lines);
    }

    boolean hasLines() {
        return !lines.isEmpty();
    }
}
