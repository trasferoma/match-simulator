package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class RoleProfilesTest {

    private static final int STRENGTH = 60;
    private static final AgeProfile NO_AGE_EFFECT = new AgeProfile(17, 36, 26, 31, 0, 0);

    private final RoleProfiles profiles = RoleProfiles.defaults();

    @ParameterizedTest
    @EnumSource(Role.class)
    void theTypicalAttributesAreTheOnesOfARosterGeneratedWithoutVariation(Role role) {
        SquadGenerator generator = new SquadGenerator(0, profiles, NO_AGE_EFFECT);
        SquadSpecification specification = specification(STRENGTH);
        Squad squad = generator.generate(specification, new MatchRandom(7L));

        PlayerAttributes typical = profiles.typicalAttributesOf(role, STRENGTH);

        List<PlayerAttributes> generated = squad.players().stream()
                .filter(player -> player.role() == role)
                .map(Player::attributes)
                .toList();
        assertThat(generated).isNotEmpty().containsOnly(typical);
    }

    @Test
    void everyAttributeIsTheStrengthPlusTheOffsetOfTheRoleAndStaminaHasItsOwnOffset() {
        AttributeOffsets midfielderOffsets = profiles.offsetsOf(Role.MIDFIELDER);
        int staminaOffset = profiles.staminaOffsetOf(Role.MIDFIELDER);

        PlayerAttributes typical = profiles.typicalAttributesOf(Role.MIDFIELDER, STRENGTH);

        assertThat(typical.passing()).isEqualTo(STRENGTH + midfielderOffsets.passing());
        assertThat(typical.positioning()).isEqualTo(STRENGTH + midfielderOffsets.positioning());
        assertThat(typical.stamina()).isEqualTo(STRENGTH + staminaOffset);
    }

    @Test
    void anAttributePushedOutOfTheScaleByTheStrengthIsClippedAtTheEdge() {
        PlayerAttributes strongGoalkeeper = profiles.typicalAttributesOf(Role.GOALKEEPER, 90);
        PlayerAttributes weakMidfielder = profiles.typicalAttributesOf(Role.MIDFIELDER, 10);

        assertThat(strongGoalkeeper.goalkeeping()).isEqualTo(PlayerAttributes.MAX_VALUE);
        assertThat(weakMidfielder.goalkeeping()).isEqualTo(PlayerAttributes.MIN_VALUE);
    }

    @Test
    void aStrengthOutOfTheScaleIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profiles.typicalAttributesOf(Role.GOALKEEPER, 101))
                .withMessageContaining("between");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profiles.typicalAttributesOf(Role.MIDFIELDER, 0))
                .withMessageContaining("between");
    }

    private static SquadSpecification specification(int strength) {
        List<String> playerNames = IntStream.rangeClosed(1, SquadGenerator.ROSTER_SIZE)
                .mapToObj(position -> "Rovers P" + position)
                .toList();
        return new SquadSpecification("Rovers", "Mister", 65, playerNames, strength);
    }
}
