package org.tasktelemetry.matchsimulator.coach.human;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class LineupLetterTest {

    @Test
    void everyRoleHasTheLetterOfItsOwnSector() {
        assertThat(LineupLetter.of(Role.GOALKEEPER)).isEqualTo(LineupLetter.GOALKEEPER);
        assertThat(LineupLetter.of(Role.DEFENDER)).isEqualTo(LineupLetter.DEFENDER);
        assertThat(LineupLetter.of(Role.MIDFIELDER)).isEqualTo(LineupLetter.MIDFIELDER);
        assertThat(LineupLetter.of(Role.FORWARD)).isEqualTo(LineupLetter.FORWARD);
    }

    @Test
    void theLetterOfARoleReturnsThatRoleAsItsSector() {
        for (Role role : Role.values()) {
            assertThat(LineupLetter.of(role).role()).contains(role);
        }
    }

    @Test
    void aNullRoleIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> LineupLetter.of(null))
                .withMessageContaining("role");
    }
}
