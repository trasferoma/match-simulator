package org.tasktelemetry.matchsimulator.league.roster;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.EnumMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;

class RosterLimitsProfileTest {

    private static Map<Role, Integer> roles(int goalkeepers, int defenders, int midfielders, int forwards) {
        Map<Role, Integer> valueByRole = new EnumMap<>(Role.class);
        valueByRole.put(Role.GOALKEEPER, goalkeepers);
        valueByRole.put(Role.DEFENDER, defenders);
        valueByRole.put(Role.MIDFIELDER, midfielders);
        valueByRole.put(Role.FORWARD, forwards);
        return valueByRole;
    }

    private static RosterLimitsProfile profile(int minimum, int maximum, Map<Role, Integer> minimums,
            Map<Role, Integer> targets) {
        return new RosterLimitsProfile(minimum, maximum, minimums, targets);
    }

    @Test
    void theDefaultsAreAnInternallyCoherentProfile() {
        RosterLimitsProfile defaults = MarketProfile.defaults().roster();
        int sumOfMinimums = defaults.minimumByRole().values().stream().mapToInt(Integer::intValue).sum();

        assertThat(defaults.minimumPlayers()).isLessThanOrEqualTo(defaults.maximumPlayers());
        assertThat(sumOfMinimums).isLessThanOrEqualTo(defaults.minimumPlayers());
        assertThat(defaults.minimumByRole().get(Role.GOALKEEPER)).isGreaterThanOrEqualTo(2);
    }

    @Test
    void theMinimumPlayersCannotExceedTheMaximum() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profile(26, 25, roles(2, 5, 5, 3), roles(2, 8, 7, 4)))
                .withMessageContaining("minimum players 26 must not exceed maximum players 25");
        assertThat(profile(18, 18, roles(2, 5, 5, 3), roles(2, 8, 7, 4)).maximumPlayers()).isEqualTo(18);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profile(0, 25, roles(2, 5, 5, 3), roles(2, 8, 7, 4)))
                .withMessageContaining("minimum players must be positive, found 0");
    }

    @Test
    void theMinimumsAndTheTargetsMustBeGivenForEveryRole() {
        Map<Role, Integer> noForwards = roles(2, 5, 5, 3);
        noForwards.remove(Role.FORWARD);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> profile(18, 25, noForwards, roles(2, 8, 7, 4)))
                .withMessageContaining("minimum by role must have a value for FORWARD");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profile(18, 25, roles(2, 5, 5, 3), noForwards))
                .withMessageContaining("target by role must have a value for FORWARD");
    }

    @Test
    void thereAreAtLeastTwoGoalkeepersInTheMinimums() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profile(18, 25, roles(1, 5, 5, 3), roles(2, 8, 7, 4)))
                .withMessageContaining("minimum goalkeepers must be at least 2, found 1");
        assertThat(profile(18, 25, roles(2, 5, 5, 3), roles(2, 8, 7, 4)).minimumByRole())
                .containsEntry(Role.GOALKEEPER, 2);
    }

    @Test
    void theMinimumsByRoleCannotAddUpToMoreThanTheMinimumPlayers() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profile(14, 25, roles(2, 5, 5, 3), roles(2, 8, 7, 4)))
                .withMessageContaining("add up to 15, above the minimum players 14");
        assertThat(profile(15, 25, roles(2, 5, 5, 3), roles(2, 8, 7, 4)).minimumPlayers()).isEqualTo(15);
    }

    @Test
    void theTargetsCannotBeBelowTheMinimumsOfTheirRole() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profile(18, 25, roles(2, 5, 5, 3), roles(2, 4, 7, 4)))
                .withMessageContaining("target of DEFENDER is 4, below its minimum 5");
        assertThat(profile(18, 25, roles(2, 5, 5, 3), roles(2, 5, 5, 3)).targetByRole())
                .containsEntry(Role.DEFENDER, 5);
    }

    @Test
    void theValuesByRoleArePositive() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> profile(18, 25, roles(2, 0, 5, 3), roles(2, 8, 7, 4)))
                .withMessageContaining("minimum by role of DEFENDER must be positive, found 0");
    }

    @Test
    void theMapsAreCopiedAndCannotBeChangedFromOutside() {
        Map<Role, Integer> minimums = roles(2, 5, 5, 3);
        RosterLimitsProfile profile = profile(18, 25, minimums, roles(2, 8, 7, 4));
        minimums.put(Role.GOALKEEPER, 9);

        assertThat(profile.minimumByRole()).containsEntry(Role.GOALKEEPER, 2);
        assertThat(profile.targetByRole()).isUnmodifiable();
        assertThatNullPointerException().isThrownBy(() -> profile(18, 25, null, roles(2, 8, 7, 4)));
        assertThatNullPointerException().isThrownBy(() -> profile(18, 25, roles(2, 5, 5, 3), null));
    }
}
