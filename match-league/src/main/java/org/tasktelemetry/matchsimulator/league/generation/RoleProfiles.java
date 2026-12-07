package org.tasktelemetry.matchsimulator.league.generation;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public record RoleProfiles(Map<Role, AttributeOffsets> offsetsByRole, Map<Role, Integer> staminaOffsetByRole) {

    public RoleProfiles {
        Objects.requireNonNull(offsetsByRole, "offsets by role must not be null");
        Map<Role, AttributeOffsets> copy = new EnumMap<>(Role.class);
        copy.putAll(offsetsByRole);
        for (Role role : Role.values()) {
            if (copy.get(role) == null) {
                throw new IllegalArgumentException("role profiles need offsets for " + role);
            }
        }
        offsetsByRole = Collections.unmodifiableMap(copy);
        staminaOffsetByRole = copyOfCompleteStaminaOffsets(staminaOffsetByRole);
    }

    public static RoleProfiles defaults() {
        Map<Role, AttributeOffsets> offsetsByRole = new EnumMap<>(Role.class);
        offsetsByRole.put(Role.GOALKEEPER, new AttributeOffsets(-4, -6, -7, -6, 8, -6, 4, 17));
        offsetsByRole.put(Role.DEFENDER, new AttributeOffsets(-2, -6, -8, 10, 10, 0, 8, -12));
        offsetsByRole.put(Role.MIDFIELDER, new AttributeOffsets(12, 6, 0, 4, 4, 2, -4, -24));
        offsetsByRole.put(Role.FORWARD, new AttributeOffsets(2, 10, 12, -14, 2, 8, 4, -24));
        Map<Role, Integer> staminaOffsetByRole = new EnumMap<>(Role.class);
        staminaOffsetByRole.put(Role.GOALKEEPER, 0);
        staminaOffsetByRole.put(Role.DEFENDER, 0);
        staminaOffsetByRole.put(Role.MIDFIELDER, 8);
        staminaOffsetByRole.put(Role.FORWARD, -4);
        return new RoleProfiles(offsetsByRole, staminaOffsetByRole);
    }

    public AttributeOffsets offsetsOf(Role role) {
        return offsetsByRole.get(role);
    }

    public int staminaOffsetOf(Role role) {
        return staminaOffsetByRole.get(role);
    }

    public PlayerAttributes typicalAttributesOf(Role role, int strength) {
        requireStrengthInScale(strength);
        AttributeOffsets offsets = offsetsOf(role);
        int stamina = strength + staminaOffsetOf(role);
        return new PlayerAttributes(
                clipToScale(strength + offsets.passing()),
                clipToScale(strength + offsets.dribbling()),
                clipToScale(strength + offsets.shooting()),
                clipToScale(strength + offsets.tackling()),
                clipToScale(strength + offsets.positioning()),
                clipToScale(strength + offsets.pace()),
                clipToScale(strength + offsets.aerial()),
                clipToScale(strength + offsets.goalkeeping()),
                clipToScale(stamina));
    }

    private static void requireStrengthInScale(int strength) {
        boolean isInScale = strength >= PlayerAttributes.MIN_VALUE && strength <= PlayerAttributes.MAX_VALUE;
        if (!isInScale) {
            throw new IllegalArgumentException("strength must be between " + PlayerAttributes.MIN_VALUE + " and "
                    + PlayerAttributes.MAX_VALUE + ", was " + strength);
        }
    }

    private static int clipToScale(int value) {
        int atLeastMinimum = Math.max(value, PlayerAttributes.MIN_VALUE);
        return Math.min(atLeastMinimum, PlayerAttributes.MAX_VALUE);
    }

    private static Map<Role, Integer> copyOfCompleteStaminaOffsets(Map<Role, Integer> staminaOffsetByRole) {
        Objects.requireNonNull(staminaOffsetByRole, "stamina offsets by role must not be null");
        Map<Role, Integer> copy = new EnumMap<>(Role.class);
        copy.putAll(staminaOffsetByRole);
        for (Role role : Role.values()) {
            if (copy.get(role) == null) {
                throw new IllegalArgumentException("role profiles need a stamina offset for " + role);
            }
        }
        return Collections.unmodifiableMap(copy);
    }
}
