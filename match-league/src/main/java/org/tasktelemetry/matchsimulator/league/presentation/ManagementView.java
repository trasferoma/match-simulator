package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record ManagementView(
        String title,
        String valueLine,
        int valuePoints,
        int maxPoints,
        String bandLine,
        String objectiveLine,
        String objectiveStatusLine,
        String cupObjectiveLine,
        String cupStatusLine,
        String lastClosingTitle,
        List<String> lastClosingLines,
        String recentTitle,
        List<String> recentLines) {

    public ManagementView {
        Objects.requireNonNull(title, "management title must not be null");
        Objects.requireNonNull(valueLine, "management value line must not be null");
        Objects.requireNonNull(bandLine, "management band line must not be null");
        Objects.requireNonNull(objectiveLine, "management objective line must not be null");
        Objects.requireNonNull(objectiveStatusLine, "management objective status line must not be null");
        Objects.requireNonNull(cupObjectiveLine, "management cup objective line must not be null");
        Objects.requireNonNull(cupStatusLine, "management cup status line must not be null");
        Objects.requireNonNull(lastClosingTitle, "management last closing title must not be null");
        Objects.requireNonNull(lastClosingLines, "management last closing lines must not be null");
        Objects.requireNonNull(recentTitle, "management recent title must not be null");
        Objects.requireNonNull(recentLines, "management recent lines must not be null");
        lastClosingLines = List.copyOf(lastClosingLines);
        recentLines = List.copyOf(recentLines);
        requireValueWithinScale(valuePoints, maxPoints);
    }

    private static void requireValueWithinScale(int valuePoints, int maxPoints) {
        if (maxPoints <= 0) {
            throw new IllegalArgumentException("management max points must be positive, found " + maxPoints);
        }
        if (valuePoints < 0 || valuePoints > maxPoints) {
            throw new IllegalArgumentException("management value points must be within 0 and the max points "
                    + maxPoints + ", found " + valuePoints);
        }
    }
}
