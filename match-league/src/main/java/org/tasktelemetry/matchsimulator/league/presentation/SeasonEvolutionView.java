package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record SeasonEvolutionView(
        String title,
        String stayingTitle,
        List<EvolvedLine> staying,
        String retiredTitle,
        List<String> retired,
        String arrivedTitle,
        List<ArrivedLine> arrived) {

    public SeasonEvolutionView {
        Objects.requireNonNull(title, "evolution view title must not be null");
        Objects.requireNonNull(stayingTitle, "evolution view staying title must not be null");
        Objects.requireNonNull(staying, "evolution view staying lines must not be null");
        Objects.requireNonNull(retiredTitle, "evolution view retired title must not be null");
        Objects.requireNonNull(retired, "evolution view retired lines must not be null");
        Objects.requireNonNull(arrivedTitle, "evolution view arrived title must not be null");
        Objects.requireNonNull(arrived, "evolution view arrived lines must not be null");
        staying = List.copyOf(staying);
        retired = List.copyOf(retired);
        arrived = List.copyOf(arrived);
    }

    public record EvolvedLine(String name, String ageText, String averageText, String starsText, String causeText) {

        public EvolvedLine {
            Objects.requireNonNull(name, "evolved line name must not be null");
            Objects.requireNonNull(ageText, "evolved line age text must not be null");
            Objects.requireNonNull(averageText, "evolved line average text must not be null");
            Objects.requireNonNull(starsText, "evolved line stars text must not be null");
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
