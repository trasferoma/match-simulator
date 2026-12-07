package org.tasktelemetry.matchsimulator.league.generation.names;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.narration.TeamShortNameConverter;

public final class TeamNameSelector {

    private final MatchRandom random;
    private final TeamShortNameConverter shortNameConverter;
    private final List<String> unusedCities;
    private final List<String> unusedSuffixes;
    private final Set<String> usedShortNames = new LinkedHashSet<>();

    public TeamNameSelector(
            List<String> cities,
            List<String> suffixes,
            MatchRandom random,
            TeamShortNameConverter shortNameConverter) {
        this.random = random;
        this.shortNameConverter = shortNameConverter;
        this.unusedCities = new ArrayList<>(cities);
        this.unusedSuffixes = new ArrayList<>(suffixes);
    }

    public String nextTeamName() {
        List<String> candidateCities = new ArrayList<>(unusedCities);
        while (!candidateCities.isEmpty()) {
            String city = removeRandom(candidateCities);
            List<String> compatibleSuffixes = findSuffixesWithUnusedInitials(city);
            if (!compatibleSuffixes.isEmpty()) {
                String suffix = pickRandom(compatibleSuffixes);
                return assign(city, suffix);
            }
        }
        throw new IllegalStateException(
                "Catalog of team names exhausted: no city and suffix left with unused initials");
    }

    private List<String> findSuffixesWithUnusedInitials(String city) {
        List<String> compatibleSuffixes = new ArrayList<>();
        for (String suffix : unusedSuffixes) {
            String shortName = shortNameOf(city, suffix);
            if (!usedShortNames.contains(shortName)) {
                compatibleSuffixes.add(suffix);
            }
        }
        return compatibleSuffixes;
    }

    private String assign(String city, String suffix) {
        String shortName = shortNameOf(city, suffix);
        usedShortNames.add(shortName);
        unusedCities.remove(city);
        unusedSuffixes.remove(suffix);
        return fullNameOf(city, suffix);
    }

    private String shortNameOf(String city, String suffix) {
        String fullName = fullNameOf(city, suffix);
        return shortNameConverter.shortNameOf(fullName);
    }

    private String fullNameOf(String city, String suffix) {
        return city + " " + suffix;
    }

    private String removeRandom(List<String> pool) {
        int index = randomIndexOf(pool);
        return pool.remove(index);
    }

    private String pickRandom(List<String> pool) {
        int index = randomIndexOf(pool);
        return pool.get(index);
    }

    private int randomIndexOf(List<String> pool) {
        int lastIndex = pool.size() - 1;
        return random.nextIntInclusive(0, lastIndex);
    }
}
