package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public record SeasonChain(long seed, List<SeasonSummary> seasons) {

    private static final String HEADING = "Serie di stagioni dal seme %d%n";

    public SeasonChain {
        Objects.requireNonNull(seasons, "seasons must not be null");
        seasons = List.copyOf(seasons);
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        String heading = String.format(Locale.ROOT, HEADING, seed);
        text.append(heading);
        for (SeasonSummary season : seasons) {
            String line = season.render();
            text.append(line);
        }
        return text.toString();
    }
}
