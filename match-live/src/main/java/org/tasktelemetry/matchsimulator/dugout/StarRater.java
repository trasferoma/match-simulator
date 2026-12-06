package org.tasktelemetry.matchsimulator.dugout;

import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class StarRater {

    public static final int MAX_STARS = 5;

    private static final int BAND_WIDTH = PlayerAttributes.MAX_VALUE / MAX_STARS;

    private static final List<ToIntFunction<PlayerAttributes>> GOALKEEPER_ATTRIBUTES = List.of(
            PlayerAttributes::goalkeeping, PlayerAttributes::positioning, PlayerAttributes::aerial);
    private static final List<ToIntFunction<PlayerAttributes>> DEFENDER_ATTRIBUTES = List.of(
            PlayerAttributes::tackling, PlayerAttributes::positioning, PlayerAttributes::aerial,
            PlayerAttributes::pace);
    private static final List<ToIntFunction<PlayerAttributes>> MIDFIELDER_ATTRIBUTES = List.of(
            PlayerAttributes::passing, PlayerAttributes::dribbling, PlayerAttributes::tackling,
            PlayerAttributes::positioning, PlayerAttributes::stamina);
    private static final List<ToIntFunction<PlayerAttributes>> FORWARD_ATTRIBUTES = List.of(
            PlayerAttributes::shooting, PlayerAttributes::dribbling, PlayerAttributes::pace,
            PlayerAttributes::positioning);

    private static final Map<Role, List<ToIntFunction<PlayerAttributes>>> RELEVANT_ATTRIBUTES_BY_ROLE = Map.of(
            Role.GOALKEEPER, GOALKEEPER_ATTRIBUTES,
            Role.DEFENDER, DEFENDER_ATTRIBUTES,
            Role.MIDFIELDER, MIDFIELDER_ATTRIBUTES,
            Role.FORWARD, FORWARD_ATTRIBUTES);

    public int starsOf(Player player) {
        double average = averageOfRelevantAttributes(player);
        long roundedAverage = Math.round(average);
        return (int) (roundedAverage - PlayerAttributes.MIN_VALUE) / BAND_WIDTH + 1;
    }

    private double averageOfRelevantAttributes(Player player) {
        PlayerAttributes attributes = player.attributes();
        List<ToIntFunction<PlayerAttributes>> relevant = RELEVANT_ATTRIBUTES_BY_ROLE.get(player.role());
        return relevant.stream()
                .mapToInt(attribute -> attribute.applyAsInt(attributes))
                .average()
                .orElseThrow();
    }
}
