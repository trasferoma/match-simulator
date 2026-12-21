package org.tasktelemetry.matchsimulator.summary.report;

import java.util.List;
import java.util.Objects;

public record MomentReadingView(String title, List<Line> lines, String emptyText, String baseLine) {

    public MomentReadingView {
        Objects.requireNonNull(title, "moment reading title must not be null");
        Objects.requireNonNull(lines, "moment reading lines must not be null");
        Objects.requireNonNull(emptyText, "moment reading empty text must not be null");
        Objects.requireNonNull(baseLine, "moment reading base line must not be null");
        lines = List.copyOf(lines);
    }

    public record Line(String text, String adviceText, boolean critical) {

        public Line {
            Objects.requireNonNull(text, "moment reading line text must not be null");
            Objects.requireNonNull(adviceText, "moment reading line advice text must not be null");
        }
    }
}
