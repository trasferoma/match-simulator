package org.tasktelemetry.matchsimulator.summary.report;

import java.util.List;
import java.util.Objects;

public record MatchAnalysisView(String title, String resultLine, List<String> lineupLines,
        String verdictLine, String shootoutNote,
        List<Cause> causes, String emptyText, List<String> baseLines) {

    public MatchAnalysisView {
        Objects.requireNonNull(title, "analysis view title must not be null");
        Objects.requireNonNull(resultLine, "analysis view result line must not be null");
        Objects.requireNonNull(lineupLines, "analysis view lineup lines must not be null");
        Objects.requireNonNull(verdictLine, "analysis view verdict line must not be null");
        Objects.requireNonNull(shootoutNote, "analysis view shootout note must not be null");
        Objects.requireNonNull(causes, "analysis view causes must not be null");
        Objects.requireNonNull(emptyText, "analysis view empty text must not be null");
        Objects.requireNonNull(baseLines, "analysis view base lines must not be null");
        lineupLines = List.copyOf(lineupLines);
        causes = List.copyOf(causes);
        baseLines = List.copyOf(baseLines);
    }

    public record Cause(String title, List<String> figureLines, String adviceText) {

        public Cause {
            Objects.requireNonNull(title, "analysis view cause title must not be null");
            Objects.requireNonNull(figureLines, "analysis view cause figure lines must not be null");
            Objects.requireNonNull(adviceText, "analysis view cause advice text must not be null");
            figureLines = List.copyOf(figureLines);
        }
    }
}
