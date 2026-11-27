package org.tasktelemetry.matchsimulator.narration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class SetupDescriptionTest {

    private final SetupDescription description = new SetupDescription(UserMessages.italian());

    @Test
    void theDescriptionIsTheFormationFollowedByTheStyleAbbreviation() {
        TeamSetup attacking = new TeamSetup(new Deployment(4, 3, 3), PlayStyle.ATTACKING);
        TeamSetup defensive = new TeamSetup(new Deployment(5, 3, 2), PlayStyle.DEFENSIVE);

        assertThat(description.of(attacking)).isEqualTo("4-3-3 off.");
        assertThat(description.of(defensive)).isEqualTo("5-3-2 dif.");
    }
}
