package org.tasktelemetry.matchsimulator.league.generation;

import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class PlayerStrengthMeter {

    public static final int ATTRIBUTES_PER_PLAYER = 9;

    private final RoleProfiles profiles;

    public PlayerStrengthMeter(RoleProfiles profiles) {
        this.profiles = Objects.requireNonNull(profiles, "role profiles must not be null");
    }

    public static PlayerStrengthMeter standard() {
        RoleProfiles roleProfiles = RoleProfiles.defaults();
        return new PlayerStrengthMeter(roleProfiles);
    }

    public int residualSumOf(Player player) {
        Objects.requireNonNull(player, "player must not be null");
        Role role = player.role();
        AttributeOffsets offsets = profiles.offsetsOf(role);
        int staminaOffset = profiles.staminaOffsetOf(role);
        PlayerAttributes attributes = player.attributes();
        return IntStream.of(
                attributes.passing() - offsets.passing(),
                attributes.dribbling() - offsets.dribbling(),
                attributes.shooting() - offsets.shooting(),
                attributes.tackling() - offsets.tackling(),
                attributes.positioning() - offsets.positioning(),
                attributes.pace() - offsets.pace(),
                attributes.aerial() - offsets.aerial(),
                attributes.goalkeeping() - offsets.goalkeeping(),
                attributes.stamina() - staminaOffset)
                .sum();
    }

    public double strengthOf(Player player) {
        int residualSum = residualSumOf(player);
        return (double) residualSum / ATTRIBUTES_PER_PLAYER;
    }
}
