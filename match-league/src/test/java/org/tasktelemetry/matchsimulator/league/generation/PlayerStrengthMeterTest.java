package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class PlayerStrengthMeterTest {

    private static final int STRENGTH = 60;
    private static final int AGE = 25;

    private final RoleProfiles roleProfiles = RoleProfiles.defaults();
    private final PlayerStrengthMeter meter = PlayerStrengthMeter.standard();

    @ParameterizedTest
    @EnumSource(Role.class)
    void aPlayerWhoseAttributesAreTheRoleOffsetsPlusAStrengthHasThatStrength(Role role) {
        Player player = playerWithEveryAttributeAt(role, STRENGTH);

        assertThat(meter.strengthOf(player)).isCloseTo(STRENGTH, within(1e-9));
        assertThat(meter.residualSumOf(player)).isEqualTo(STRENGTH * PlayerStrengthMeter.ATTRIBUTES_PER_PLAYER);
    }

    @Test
    void aMissingPlayerIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> meter.strengthOf(null));
    }

    private Player playerWithEveryAttributeAt(Role role, int strength) {
        AttributeOffsets offsets = roleProfiles.offsetsOf(role);
        int stamina = strength + roleProfiles.staminaOffsetOf(role);
        PlayerAttributes attributes = new PlayerAttributes(
                strength + offsets.passing(),
                strength + offsets.dribbling(),
                strength + offsets.shooting(),
                strength + offsets.tackling(),
                strength + offsets.positioning(),
                strength + offsets.pace(),
                strength + offsets.aerial(),
                strength + offsets.goalkeeping(),
                stamina);
        return new Player("Measured " + role, role, AGE, attributes);
    }
}
