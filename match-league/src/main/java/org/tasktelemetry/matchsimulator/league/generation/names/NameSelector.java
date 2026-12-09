package org.tasktelemetry.matchsimulator.league.generation.names;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.narration.TeamShortNameConverter;

public final class NameSelector {

    private final MatchRandom random;
    private final TeamNameSelector teamNameSelector;
    private final List<String> unusedCoachNames;
    private final List<String> playerNamePool;

    public NameSelector(NameCatalog catalog, MatchRandom random) {
        Objects.requireNonNull(catalog, "catalog must not be null");
        Objects.requireNonNull(random, "random must not be null");
        this.random = random;
        this.teamNameSelector = createTeamNameSelector(catalog, random);
        List<String> personNames = personNames(catalog);
        this.unusedCoachNames = new ArrayList<>(personNames);
        this.playerNamePool = personNames;
    }

    public String nextTeamName() {
        return teamNameSelector.nextTeamName();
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

    public String freeNameFor(MatchRandom random, Collection<String> taken) {
        Objects.requireNonNull(random, "random must not be null");
        Objects.requireNonNull(taken, "taken names must not be null");
        Set<String> takenNames = new LinkedHashSet<>(taken);
        List<String> freeNames = playerNamePool.stream()
                .filter(name -> !takenNames.contains(name))
                .toList();
        if (freeNames.isEmpty()) {
            throw new IllegalStateException("Catalog of player names exhausted: no free combinations left");
        }
        int lastIndex = freeNames.size() - 1;
        int index = random.nextIntInclusive(0, lastIndex);
        return freeNames.get(index);
    }

    private String takeRandom(List<String> pool, String catalogName) {
        if (pool.isEmpty()) {
            throw new IllegalStateException("Catalog of " + catalogName + "s exhausted: no new combinations left");
        }
        int lastIndex = pool.size() - 1;
        int index = random.nextIntInclusive(0, lastIndex);
        return pool.remove(index);
    }

    private static TeamNameSelector createTeamNameSelector(NameCatalog catalog, MatchRandom random) {
        TeamShortNameConverter shortNameConverter = new TeamShortNameConverter();
        List<String> cities = catalog.cities();
        List<String> suffixes = catalog.suffixes();
        return new TeamNameSelector(cities, suffixes, random, shortNameConverter);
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
