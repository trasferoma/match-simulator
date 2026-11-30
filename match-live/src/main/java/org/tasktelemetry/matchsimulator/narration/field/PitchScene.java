package org.tasktelemetry.matchsimulator.narration.field;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.tasktelemetry.matchsimulator.engine.MatchSide;

public record PitchScene(List<PlayerSpot> players, PitchPoint ball, Optional<FieldPlayer> holder) {

    private static final int MAX_PLAYERS_PER_SIDE = 11;

    public PitchScene {
        Objects.requireNonNull(players, "scene players must not be null");
        Objects.requireNonNull(ball, "scene ball must not be null");
        Objects.requireNonNull(holder, "scene ball holder must not be null");
        players = List.copyOf(players);
        Set<FieldPlayer> inScene = fieldPlayersOf(players);
        requireNoRepeatedPlayer(players, inScene);
        requireAtMostAFullSquad(inScene);
        requireHolderInScene(holder, inScene);
    }

    public Optional<PitchPoint> positionOf(FieldPlayer player) {
        return players.stream()
                .filter(spot -> spot.player().equals(player))
                .map(PlayerSpot::position)
                .findFirst();
    }

    private static Set<FieldPlayer> fieldPlayersOf(List<PlayerSpot> players) {
        Set<FieldPlayer> fieldPlayers = new HashSet<>();
        for (PlayerSpot spot : players) {
            fieldPlayers.add(spot.player());
        }
        return fieldPlayers;
    }

    private static void requireNoRepeatedPlayer(List<PlayerSpot> players, Set<FieldPlayer> inScene) {
        if (inScene.size() != players.size()) {
            throw new IllegalArgumentException("a player must appear only once in a scene, " + players.size()
                    + " spots hold " + inScene.size() + " players");
        }
    }

    private static void requireAtMostAFullSquad(Set<FieldPlayer> inScene) {
        for (MatchSide side : MatchSide.values()) {
            long onTheSide = inScene.stream().filter(player -> player.side() == side).count();
            if (onTheSide > MAX_PLAYERS_PER_SIDE) {
                throw new IllegalArgumentException("a scene holds at most " + MAX_PLAYERS_PER_SIDE
                        + " players per side, " + side + " has " + onTheSide);
            }
        }
    }

    private static void requireHolderInScene(Optional<FieldPlayer> holder, Set<FieldPlayer> inScene) {
        if (holder.isPresent() && !inScene.contains(holder.get())) {
            throw new IllegalArgumentException("the ball holder must be among the scene players, was " + holder.get());
        }
    }
}
