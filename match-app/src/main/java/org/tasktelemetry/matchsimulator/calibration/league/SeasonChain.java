package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

public record SeasonChain(long seed, List<SeasonSummary> seasons, List<EvolutionMeasure> evolutions) {

    private static final String HEADING = "Serie di stagioni dal seme %d%n";

    public SeasonChain {
        Objects.requireNonNull(seasons, "seasons must not be null");
        Objects.requireNonNull(evolutions, "evolutions must not be null");
        seasons = List.copyOf(seasons);
        evolutions = List.copyOf(evolutions);
        requireNoEvolutionOrOnePerSeason(seasons, evolutions);
    }

    public SeasonChain(long seed, List<SeasonSummary> seasons) {
        this(seed, seasons, List.of());
    }

    public boolean hasEvolutionMeasures() {
        return !evolutions.isEmpty();
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        String heading = String.format(Locale.ROOT, HEADING, seed);
        text.append(heading);
        for (int index = 0; index < seasons.size(); index++) {
            String line = seasons.get(index).render();
            text.append(line);
            appendEvolutionOf(index, text);
        }
        return text.toString();
    }

    private void appendEvolutionOf(int index, StringBuilder text) {
        if (!hasEvolutionMeasures()) {
            return;
        }
        String evolutionLine = evolutions.get(index).render();
        text.append(evolutionLine);
    }

    private static void requireNoEvolutionOrOnePerSeason(List<SeasonSummary> seasons,
            List<EvolutionMeasure> evolutions) {
        boolean noEvolution = evolutions.isEmpty();
        boolean onePerSeason = evolutions.size() == seasons.size();
        if (!noEvolution && !onePerSeason) {
            throw new IllegalArgumentException("evolution measures must be one per season or none, were "
                    + evolutions.size() + " for " + seasons.size() + " seasons");
        }
    }
}
