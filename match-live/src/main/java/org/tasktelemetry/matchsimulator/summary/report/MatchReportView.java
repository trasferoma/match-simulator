package org.tasktelemetry.matchsimulator.summary.report;

import java.util.List;
import java.util.Objects;

public record MatchReportView(List<ReportSection> sections) {

    public MatchReportView {
        Objects.requireNonNull(sections, "sections must not be null");
        sections = List.copyOf(sections);
    }
}
