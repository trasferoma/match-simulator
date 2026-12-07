package org.tasktelemetry.matchsimulator.league.generation.names;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;

public final class NameSelector {

    private final MatchRandom random;
    private final List<String> unusedTeamNames;
    private final List<String> unusedCoachNames;
    private final List<String> playerNamePool;

    public NameSelector(NameCatalog catalog, MatchRandom random) {
        Objects.requireNonNull(catalog, "catalog must not be null");
        Objects.requireNonNull(random, "random must not be null");
        this.random = random;
        List<String> allTeamNames = teamNames(catalog);
        this.unusedTeamNames = new ArrayList<>(allTeamNames);
        List<String> personNames = personNames(catalog);
        this.unusedCoachNames = new ArrayList<>(personNames);
        this.playerNamePool = personNames;
    }

    public String nextTeamName() {
        return takeRandom(unusedTeamNames, "team name");
    }

    public String nextCoachName() {
        return takeRandom(unusedCoachNames, "coach name");
    }

    public List<String> nextPlayerNames(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative: " + count);
        }
        List<String> unusedInThisList = new ArrayList<>(playerNamePool);
        List<String> names = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String name = takeRandom(unusedInThisList, "player name");
            names.add(name);
        }
        return names;
    }

    private String takeRandom(List<String> pool, String catalogName) {
        if (pool.isEmpty()) {
            throw new IllegalStateException("Catalog of " + catalogName + "s exhausted: no new combinations left");
        }
        int lastIndex = pool.size() - 1;
        int index = random.nextIntInclusive(0, lastIndex);
        return pool.remove(index);
    }

    private static List<String> teamNames(NameCatalog catalog) {
        List<String> places = catalog.places();
        return catalog.clubPatterns().stream()
                .flatMap(pattern -> clubNames(pattern, places))
                .distinct()
                .toList();
    }

    private static Stream<String> clubNames(String pattern, List<String> places) {
        return places.stream()
                .map(place -> pattern.replace(NameCatalog.PLACE_PLACEHOLDER, place));
    }

    private static List<String> personNames(NameCatalog catalog) {
        List<String> lastNames = catalog.lastNames();
        return catalog.firstNames().stream()
                .flatMap(firstName -> fullNames(firstName, lastNames))
                .distinct()
                .toList();
    }

    private static Stream<String> fullNames(String firstName, List<String> lastNames) {
        return lastNames.stream()
                .map(lastName -> firstName + " " + lastName);
    }
}
