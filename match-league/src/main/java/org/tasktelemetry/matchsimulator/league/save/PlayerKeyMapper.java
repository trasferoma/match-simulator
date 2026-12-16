package org.tasktelemetry.matchsimulator.league.save;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

final class PlayerKeyMapper {

    private final League league;

    PlayerKeyMapper(League league) {
        this.league = Objects.requireNonNull(league, "league must not be null");
    }

    Optional<PlayerKey> keyOf(PlayerId id) {
        Optional<String> teamName = league.teamNameOf(id);
        Optional<Player> player = league.playerOf(id);
        if (teamName.isEmpty() || player.isEmpty()) {
            return Optional.empty();
        }
        PlayerKey key = new PlayerKey(teamName.get(), player.get().name());
        return Optional.of(key);
    }

    <V> List<Map.Entry<PlayerKey, V>> entriesInSavedOrder(Map<PlayerId, V> entries) {
        Comparator<Map.Entry<PlayerKey, V>> byKey = Map.Entry.comparingByKey();
        return entries.entrySet().stream()
                .map(this::keyed)
                .flatMap(Optional::stream)
                .sorted(byKey)
                .toList();
    }

    private <V> Optional<Map.Entry<PlayerKey, V>> keyed(Map.Entry<PlayerId, V> entry) {
        Optional<PlayerKey> key = keyOf(entry.getKey());
        return key.map(found -> Map.entry(found, entry.getValue()));
    }
}
