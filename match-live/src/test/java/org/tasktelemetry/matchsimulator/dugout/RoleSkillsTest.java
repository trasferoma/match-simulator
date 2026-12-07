package org.tasktelemetry.matchsimulator.dugout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class RoleSkillsTest {

    private final RoleSkills roleSkills = new RoleSkills();
    private final StarRater rater = new StarRater();

    @Test
    void aGoalkeeperCountsOnGoalkeepingPositioningAndAerial() {
        assertThat(roleSkills.keySkillsOf(Role.GOALKEEPER))
                .containsExactly(Skill.GOALKEEPING, Skill.POSITIONING, Skill.AERIAL);
    }

    @Test
    void aDefenderCountsOnTacklingPositioningAerialAndPace() {
        assertThat(roleSkills.keySkillsOf(Role.DEFENDER))
                .containsExactly(Skill.TACKLING, Skill.POSITIONING, Skill.AERIAL, Skill.PACE);
    }

    @Test
    void aMidfielderCountsOnPassingDribblingTacklingPositioningAndStamina() {
        assertThat(roleSkills.keySkillsOf(Role.MIDFIELDER))
                .containsExactly(Skill.PASSING, Skill.DRIBBLING, Skill.TACKLING, Skill.POSITIONING,
                        Skill.STAMINA);
    }

    @Test
    void aForwardCountsOnShootingDribblingPaceAndPositioning() {
        assertThat(roleSkills.keySkillsOf(Role.FORWARD))
                .containsExactly(Skill.SHOOTING, Skill.DRIBBLING, Skill.PACE, Skill.POSITIONING);
    }

    @Test
    void everyRoleHasKeySkills() {
        for (Role role : Role.values()) {
            assertThat(roleSkills.keySkillsOf(role)).as(role.name()).isNotEmpty();
        }
    }

    @Test
    void aSkillIsKeyOnlyForTheRolesThatListIt() {
        assertThat(roleSkills.isKeySkill(Role.GOALKEEPER, Skill.GOALKEEPING)).isTrue();
        assertThat(roleSkills.isKeySkill(Role.FORWARD, Skill.GOALKEEPING)).isFalse();
        assertThat(roleSkills.isKeySkill(Role.DEFENDER, Skill.SHOOTING)).isFalse();
    }

    @Test
    void aSkillReadsItsValueFromThePlayerAttributes() {
        PlayerAttributes attributes = new PlayerAttributes(1, 2, 3, 4, 5, 6, 7, 8, 9);

        assertThat(Skill.PASSING.valueIn(attributes)).isEqualTo(1);
        assertThat(Skill.DRIBBLING.valueIn(attributes)).isEqualTo(2);
        assertThat(Skill.SHOOTING.valueIn(attributes)).isEqualTo(3);
        assertThat(Skill.TACKLING.valueIn(attributes)).isEqualTo(4);
        assertThat(Skill.POSITIONING.valueIn(attributes)).isEqualTo(5);
        assertThat(Skill.PACE.valueIn(attributes)).isEqualTo(6);
        assertThat(Skill.AERIAL.valueIn(attributes)).isEqualTo(7);
        assertThat(Skill.GOALKEEPING.valueIn(attributes)).isEqualTo(8);
        assertThat(Skill.STAMINA.valueIn(attributes)).isEqualTo(9);
    }

    @Test
    void theStarsOfFixedCasesAreTheOnesOfBeforeTheExtraction() {
        PlayerAttributes attributes = new PlayerAttributes(30, 40, 50, 60, 70, 80, 90, 20, 10);

        assertThat(starsOf(Role.GOALKEEPER, attributes)).isEqualTo(3);
        assertThat(starsOf(Role.DEFENDER, attributes)).isEqualTo(4);
        assertThat(starsOf(Role.MIDFIELDER, attributes)).isEqualTo(3);
        assertThat(starsOf(Role.FORWARD, attributes)).isEqualTo(3);
    }

    @Test
    void aNullArgumentIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> roleSkills.keySkillsOf(null));
        assertThatNullPointerException().isThrownBy(() -> roleSkills.isKeySkill(Role.FORWARD, null));
    }

    private int starsOf(Role role, PlayerAttributes attributes) {
        Player player = new Player("Giocatore Prova", role, Player.DEFAULT_AGE, attributes);
        return rater.starsOf(player);
    }
}
