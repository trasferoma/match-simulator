package org.tasktelemetry.matchsimulator.league.academy;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;

public record AcademyIntakes(Map<String, List<Player>> playersByTeam) {

    private static final List<Player> NO_PLAYERS = List.of();
    private static final AcademyIntakes NONE = noIntakes();

    public AcademyIntakes {
        Objects.requireNonNull(playersByTeam, "academy intakes must not be null");
        playersByTeam = copyOf(playersByTeam);
    }

    public static AcademyIntakes none() {
        return NONE;
    }

    private static AcademyIntakes noIntakes() {
        Map<String, List<Player>> empty = new LinkedHashMap<>();
        return new AcademyIntakes(empty);
    }

    public List<Player> playersOf(String teamName) {
        return playersByTeam.getOrDefault(teamName, NO_PLAYERS);
    }

    public int count() {
        return playersByTeam.values().stream()
                .mapToInt(List::size)
                .sum();
    }

    private static Map<String, List<Player>> copyOf(Map<String, List<Player>> source) {
        Map<String, List<Player>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<Player>> entry : source.entrySet()) {
            String teamName = Objects.requireNonNull(entry.getKey(), "academy intakes team name must not be null");
            List<Player> players = copyPlayers(teamName, entry.getValue());
            copy.put(teamName, players);
        }
        return Collections.unmodifiableMap(copy);
    }

    private static List<Player> copyPlayers(String teamName, List<Player> players) {
        Objects.requireNonNull(players, "academy intakes players of " + teamName + " must not be null");
        return List.copyOf(players);
    }
}
