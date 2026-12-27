package org.tasktelemetry.matchsimulator.league.management.morale;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record LeagueMorale(Map<String, TeamMorale> teams) {

    private static final Map<String, TeamMorale> NO_TEAMS = Collections.emptyMap();
    private static final LeagueMorale NEUTRAL = new LeagueMorale(NO_TEAMS);

    public LeagueMorale {
        Objects.requireNonNull(teams, "morale teams must not be null");
        Map<String, TeamMorale> insertionOrdered = new LinkedHashMap<>(teams);
        teams = Collections.unmodifiableMap(insertionOrdered);
    }

    public static LeagueMorale neutral() {
        return NEUTRAL;
    }

    public TeamMorale moraleOf(String teamName) {
        TeamMorale recorded = teams.get(teamName);
        return recorded != null ? recorded : TeamMorale.opening();
    }

    public LeagueMorale with(String teamName, TeamMorale morale) {
        Objects.requireNonNull(teamName, "team name must not be null");
        Objects.requireNonNull(morale, "team morale must not be null");
        Map<String, TeamMorale> updated = new LinkedHashMap<>(teams);
        updated.put(teamName, morale);
        return new LeagueMorale(updated);
    }
}
