package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record SeasonEvolutionView(
        String title,
        List<EvolvedGroup> stayingGroups,
        String unchangedSummary,
        int maxStars,
        String retiredTitle,
        List<String> retired,
        String arrivedTitle,
        List<ArrivedLine> arrived,
        String releasedTitle,
        List<String> released,
        String soldTitle,
        List<String> sold) {

    private static final String NO_TEXT = "";
    private static final List<String> NO_RELEASED = List.of();
    private static final List<String> NO_SOLD = List.of();

    public SeasonEvolutionView(
            String title,
            List<EvolvedGroup> stayingGroups,
            String unchangedSummary,
            int maxStars,
            String retiredTitle,
            List<String> retired,
            String arrivedTitle,
            List<ArrivedLine> arrived,
            String releasedTitle,
            List<String> released) {
        this(title, stayingGroups, unchangedSummary, maxStars, retiredTitle, retired, arrivedTitle, arrived,
                releasedTitle, released, NO_TEXT, NO_SOLD);
    }

    public SeasonEvolutionView(
            String title,
            List<EvolvedGroup> stayingGroups,
            String unchangedSummary,
            int maxStars,
            String retiredTitle,
            List<String> retired,
            String arrivedTitle,
            List<ArrivedLine> arrived) {
        this(title, stayingGroups, unchangedSummary, maxStars, retiredTitle, retired, arrivedTitle, arrived,
                NO_TEXT, NO_RELEASED, NO_TEXT, NO_SOLD);
    }

    public SeasonEvolutionView {
        Objects.requireNonNull(title, "evolution view title must not be null");
        Objects.requireNonNull(stayingGroups, "evolution view staying groups must not be null");
        Objects.requireNonNull(unchangedSummary, "evolution view unchanged summary must not be null");
        Objects.requireNonNull(retiredTitle, "evolution view retired title must not be null");
        Objects.requireNonNull(retired, "evolution view retired lines must not be null");
        Objects.requireNonNull(arrivedTitle, "evolution view arrived title must not be null");
        Objects.requireNonNull(arrived, "evolution view arrived lines must not be null");
        Objects.requireNonNull(releasedTitle, "evolution view released title must not be null");
        Objects.requireNonNull(released, "evolution view released lines must not be null");
        Objects.requireNonNull(soldTitle, "evolution view sold title must not be null");
        Objects.requireNonNull(sold, "evolution view sold lines must not be null");
        stayingGroups = List.copyOf(stayingGroups);
        retired = List.copyOf(retired);
        arrived = List.copyOf(arrived);
        released = List.copyOf(released);
        sold = List.copyOf(sold);
    }

    public record EvolvedGroup(String title, List<EvolvedLine> lines) {

        public EvolvedGroup {
            Objects.requireNonNull(title, "evolved group title must not be null");
            Objects.requireNonNull(lines, "evolved group lines must not be null");
            lines = List.copyOf(lines);
        }

        public boolean hasLines() {
            return !lines.isEmpty();
        }
    }

    public record EvolvedLine(
            String name,
            String ageText,
            String averageText,
            int starsBefore,
            int starsAfter,
            StarsTrend starsTrend,
            String causeText) {

        public EvolvedLine {
            Objects.requireNonNull(name, "evolved line name must not be null");
            Objects.requireNonNull(ageText, "evolved line age text must not be null");
            Objects.requireNonNull(averageText, "evolved line average text must not be null");
            Objects.requireNonNull(starsTrend, "evolved line stars trend must not be null");
            Objects.requireNonNull(causeText, "evolved line cause text must not be null");
        }
    }

    public record ArrivedLine(
            String name,
            String roleText,
            String ageText,
            String starsText,
            String growthText,
            String resilienceText) {

        public ArrivedLine {
            Objects.requireNonNull(name, "arrived line name must not be null");
            Objects.requireNonNull(roleText, "arrived line role text must not be null");
            Objects.requireNonNull(ageText, "arrived line age text must not be null");
            Objects.requireNonNull(starsText, "arrived line stars text must not be null");
            Objects.requireNonNull(growthText, "arrived line growth text must not be null");
            Objects.requireNonNull(resilienceText, "arrived line resilience text must not be null");
        }
    }
}
