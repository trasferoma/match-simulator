package org.tasktelemetry.matchsimulator.narration.field;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer.Placement;

final class NearestOpponentFinder {

    private static final double PITCH_WIDTH_METRES = 68.0;
    private static final double PITCH_LENGTH_METRES = 105.0;

    Optional<FieldPlayer> closestToBall(Placement placement, MatchSide opponents, FieldLineups lineups) {
        List<FieldPlayer> candidates = placement.positions().keySet().stream()
                .filter(player -> player.side() == opponents)
                .toList();
        if (candidates.size() == 1) {
            FieldPlayer onlyOpponent = candidates.get(0);
            return Optional.of(onlyOpponent);
        }
        Comparator<FieldPlayer> byDistance = Comparator.comparingDouble(player -> distanceToBall(placement, player));
        return candidates.stream()
                .filter(player -> isOutfieldPlayer(lineups, player))
                .sorted(byDistance)
                .findFirst();
    }

    List<FieldPlayer> closestOutfieldPlayersToBall(Placement placement, MatchSide side, FieldLineups lineups,
            int count) {
        Comparator<FieldPlayer> byDistance = Comparator.comparingDouble(player -> distanceToBall(placement, player));
        return placement.positions().keySet().stream()
                .filter(player -> player.side() == side)
                .filter(player -> isOutfieldPlayer(lineups, player))
                .sorted(byDistance)
                .limit(count)
                .toList();
    }

    private static boolean isOutfieldPlayer(FieldLineups lineups, FieldPlayer player) {
        Optional<Role> sector = lineups.sectorOf(player);
        return sector.isPresent() && sector.get() != Role.GOALKEEPER;
    }

    private static double distanceToBall(Placement placement, FieldPlayer player) {
        PitchPoint position = placement.positions().get(player);
        PitchPoint ball = placement.ball();
        double width = (position.x() - ball.x()) * PITCH_WIDTH_METRES;
        double length = (position.y() - ball.y()) * PITCH_LENGTH_METRES;
        return StrictMath.hypot(width, length);
    }
}
