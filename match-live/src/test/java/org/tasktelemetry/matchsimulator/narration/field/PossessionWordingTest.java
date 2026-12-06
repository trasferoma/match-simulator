package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.tasktelemetry.matchsimulator.narration.NarrationEvents.HOME_FORWARD;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class PossessionWordingTest {

    private final PossessionWording wording = PossessionWording.italian();

    @Test
    void theHolderIsDescribedWithTheNameAndTheRoleInItalian() {
        FieldPlayer holder = new FieldPlayer(HOME_FORWARD, MatchSide.HOME);
        PlayerSpot spot = new PlayerSpot(holder, new PitchPoint(0.5, 0.5));
        PitchScene scene = new PitchScene(List.of(spot), new PitchPoint(0.5, 0.5), Optional.of(holder));

        String described = wording.describe(scene);

        assertThat(described).isEqualTo("Rossi (attaccante)");
    }

    @Test
    void aLooseBallHasNoHolderToDescribe() {
        PitchScene scene = new PitchScene(List.of(), new PitchPoint(0.5, 0.5), Optional.empty());

        String described = wording.describe(scene);

        assertThat(described).isEqualTo("Palla libera");
    }

    @Test
    void everyPossessionTextHasItsItalianMessage() {
        UserMessages italian = UserMessages.italian();
        for (PossessionText text : PossessionText.values()) {
            assertThat(italian.has(text)).as(text.name()).isTrue();
        }
    }
}
