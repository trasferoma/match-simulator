package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record MarketView(
        String title,
        String balanceLine,
        List<String> bandLabels,
        List<String> roleLabels,
        MarketFilterView filter,
        List<MarketLineView> lines,
        String emptyLine,
        String closedLine) {

    public MarketView {
        Objects.requireNonNull(title, "market title must not be null");
        Objects.requireNonNull(balanceLine, "market balance line must not be null");
        Objects.requireNonNull(bandLabels, "market band labels must not be null");
        Objects.requireNonNull(roleLabels, "market role labels must not be null");
        Objects.requireNonNull(filter, "market filter must not be null");
        Objects.requireNonNull(lines, "market lines must not be null");
        Objects.requireNonNull(emptyLine, "market empty line must not be null");
        Objects.requireNonNull(closedLine, "market closed line must not be null");
        bandLabels = List.copyOf(bandLabels);
        roleLabels = List.copyOf(roleLabels);
        lines = List.copyOf(lines);
    }
}
