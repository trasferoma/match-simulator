package org.tasktelemetry.matchsimulator.league.model;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;

public record LeagueTeam(Squad squad, TeamTier tier, List<PlayerId> playerIds) {

    private static final List<PlayerId> NO_IDS = List.of();

    public LeagueTeam {
        Objects.requireNonNull(squad, "league team squad must not be null");
        Objects.requireNonNull(tier, "league team tier must not be null");
        Objects.requireNonNull(playerIds, "league team player ids must not be null");
        playerIds = List.copyOf(playerIds);
        requireNoneOrOnePerPlayer(squad, playerIds);
        requireNoRepeatedId(squad, playerIds);
    }

    public LeagueTeam(Squad squad, TeamTier tier) {
        this(squad, tier, NO_IDS);
    }

    public String name() {
        return squad.name();
    }

    public boolean hasIds() {
        return !playerIds.isEmpty();
    }

    public PlayerId idOf(String playerName) {
        requireIds();
        List<Player> players = squad.players();
        for (int position = 0; position < players.size(); position++) {
            if (players.get(position).name().equals(playerName)) {
                return playerIds.get(position);
            }
        }
        throw new IllegalArgumentException("unknown player of " + name() + ": " + playerName);
    }

    public Optional<PlayerId> findIdOf(String playerName) {
        if (!hasIds()) {
            return Optional.empty();
        }
        List<Player> players = squad.players();
        for (int position = 0; position < players.size(); position++) {
            if (players.get(position).name().equals(playerName)) {
                PlayerId id = playerIds.get(position);
                return Optional.of(id);
            }
        }
        return Optional.empty();
    }

    public Optional<Player> playerOf(PlayerId id) {
        int position = playerIds.indexOf(id);
        if (position < 0) {
            return Optional.empty();
        }
        Player player = squad.players().get(position);
        return Optional.of(player);
    }

    private void requireIds() {
        if (!hasIds()) {
            throw new IllegalStateException("the team " + name() + " has no player ids");
        }
    }

    private static void requireNoneOrOnePerPlayer(Squad squad, List<PlayerId> playerIds) {
        int playerCount = squad.players().size();
        boolean noneOrOnePerPlayer = playerIds.isEmpty() || playerIds.size() == playerCount;
        if (!noneOrOnePerPlayer) {
            throw new IllegalArgumentException("team " + squad.name() + " must have one player id per player ("
                    + playerCount + ") or none, found " + playerIds.size());
        }
    }

    private static void requireNoRepeatedId(Squad squad, List<PlayerId> playerIds) {
        Set<PlayerId> seen = new LinkedHashSet<>();
        for (PlayerId id : playerIds) {
            if (!seen.add(id)) {
                throw new IllegalArgumentException("player ids must be unique in team " + squad.name()
                        + ", repeated: " + id.value());
            }
        }
    }
}
