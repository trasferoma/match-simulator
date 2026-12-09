package org.tasktelemetry.matchsimulator.summary;

import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Team;

final class MatchAppearances {

    private final Map<MatchSide, Map<String, PlayerAppearance>> bySide;

    private MatchAppearances(Map<MatchSide, Map<String, PlayerAppearance>> bySide) {
        this.bySide = bySide;
    }

    static MatchAppearances of(Team home, Team away) {
        Map<MatchSide, Map<String, PlayerAppearance>> bySide = new EnumMap<>(MatchSide.class);
        Map<String, PlayerAppearance> homeAppearances = appearancesOf(home);
        Map<String, PlayerAppearance> awayAppearances = appearancesOf(away);
        bySide.put(MatchSide.HOME, homeAppearances);
        bySide.put(MatchSide.AWAY, awayAppearances);
        return new MatchAppearances(bySide);
    }

    List<PlayerAppearance> inFormationOrder(MatchSide side) {
        Map<String, PlayerAppearance> sideAppearances = bySide.get(side);
        Collection<PlayerAppearance> appearances = sideAppearances.values();
        return List.copyOf(appearances);
    }

    List<PlayerAppearance> onPitch(MatchSide side) {
        return inFormationOrder(side).stream()
                .filter(PlayerAppearance::isOnPitch)
                .toList();
    }

    Optional<PlayerAppearance> primaryOf(Participants participants) {
        Optional<Player> player = participants.primary();
        Optional<MatchSide> side = participants.primarySide();
        if (player.isEmpty() || side.isEmpty()) {
            return Optional.empty();
        }
        MatchSide primarySide = side.get();
        Player primaryPlayer = player.get();
        return find(primarySide, primaryPlayer);
    }

    Optional<PlayerAppearance> secondaryOf(Participants participants) {
        Optional<Player> player = participants.secondary();
        Optional<MatchSide> side = participants.secondarySide();
        if (player.isEmpty() || side.isEmpty()) {
            return Optional.empty();
        }
        MatchSide secondarySide = side.get();
        Player secondaryPlayer = player.get();
        return find(secondarySide, secondaryPlayer);
    }

    private Optional<PlayerAppearance> find(MatchSide side, Player player) {
        Map<String, PlayerAppearance> sideAppearances = bySide.get(side);
        PlayerAppearance appearance = sideAppearances.get(player.name());
        return Optional.ofNullable(appearance);
    }

    private static Map<String, PlayerAppearance> appearancesOf(Team team) {
        Map<String, PlayerAppearance> appearances = new LinkedHashMap<>();
        for (Player starter : team.starters()) {
            PlayerAppearance appearance = PlayerAppearance.starter(starter);
            appearances.put(starter.name(), appearance);
        }
        for (Player benchPlayer : team.bench()) {
            PlayerAppearance appearance = PlayerAppearance.substitute(benchPlayer);
            appearances.put(benchPlayer.name(), appearance);
        }
        return appearances;
    }
}
