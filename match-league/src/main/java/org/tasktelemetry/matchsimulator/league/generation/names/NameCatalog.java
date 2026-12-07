package org.tasktelemetry.matchsimulator.league.generation.names;

import java.util.List;
import java.util.Objects;

public record NameCatalog(
        List<String> places,
        List<String> clubPatterns,
        List<String> firstNames,
        List<String> lastNames) {

    public static final String PLACE_PLACEHOLDER = "{0}";

    public NameCatalog {
        Objects.requireNonNull(places, "places must not be null");
        Objects.requireNonNull(clubPatterns, "clubPatterns must not be null");
        Objects.requireNonNull(firstNames, "firstNames must not be null");
        Objects.requireNonNull(lastNames, "lastNames must not be null");
        places = List.copyOf(places);
        clubPatterns = List.copyOf(clubPatterns);
        firstNames = List.copyOf(firstNames);
        lastNames = List.copyOf(lastNames);
        requirePlaceholderInEveryPattern(clubPatterns);
    }

    private static void requirePlaceholderInEveryPattern(List<String> clubPatterns) {
        for (String pattern : clubPatterns) {
            if (!pattern.contains(PLACE_PLACEHOLDER)) {
                throw new IllegalArgumentException(
                        "club pattern must contain " + PLACE_PLACEHOLDER + ": " + pattern);
            }
        }
    }
}
