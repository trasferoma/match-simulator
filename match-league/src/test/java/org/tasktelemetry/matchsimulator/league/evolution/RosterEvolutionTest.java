package org.tasktelemetry.matchsimulator.league.evolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;

class RosterEvolutionTest {

    private static final PlayerAttributes ATTRIBUTES = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
    private static final Squad SQUAD = TestSquads.squad("Reds");
    private static final Player RETIRED = new Player("Vecchi", Role.FORWARD, 35, ATTRIBUTES);
    private static final Player RELEASED = new Player("Scaduti", Role.DEFENDER, 29, ATTRIBUTES);
    private static final Player ARRIVED =new Player("Giovani", Role.FORWARD, 17, ATTRIBUTES);
    private static final PlayerEvolution EVOLVED = new PlayerEvolution(
            new Player("Rossi", Role.DEFENDER, 30, ATTRIBUTES),
            new Player("Rossi", Role.DEFENDER, 31, ATTRIBUTES),
            new AgeSteps(-2, -1, 0),
            1);

    @Test
    void aRosterEvolutionKeepsTheNewSquadAndTheThreeLists() {
        RosterEvolution evolution = new RosterEvolution("Reds", SQUAD, List.of(EVOLVED), List.of(RETIRED),
                List.of(ARRIVED));

        assertThat(evolution.teamName()).isEqualTo("Reds");
        assertThat(evolution.squad()).isEqualTo(SQUAD);
        assertThat(evolution.evolved()).containsExactly(EVOLVED);
        assertThat(evolution.retired()).containsExactly(RETIRED);
        assertThat(evolution.arrived()).containsExactly(ARRIVED);
    }

    @Test
    void theListsAreCopiedAndNotModifiable() {
        List<Player> retired = new ArrayList<>(List.of(RETIRED));
        RosterEvolution evolution = new RosterEvolution("Reds", SQUAD, List.of(EVOLVED), retired, List.of());

        retired.clear();

        assertThat(evolution.retired()).containsExactly(RETIRED);
        assertThatThrownBy(() -> evolution.retired().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> evolution.evolved().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> evolution.arrived().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theReleasedPlayersAreKeptCopiedAndNotModifiable() {
        List<Player> released = new ArrayList<>(List.of(RELEASED));
        RosterEvolution evolution = new RosterEvolution("Reds", SQUAD, List.of(EVOLVED), List.of(RETIRED), released,
                List.of(ARRIVED));

        released.clear();

        assertThat(evolution.released()).containsExactly(RELEASED);
        assertThatThrownBy(() -> evolution.released().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theFiveComponentFormLeavesTheReleasedPlayersEmpty() {
        RosterEvolution evolution = new RosterEvolution("Reds", SQUAD, List.of(EVOLVED), List.of(RETIRED),
                List.of(ARRIVED));

        assertThat(evolution.released()).isEmpty();
        assertThat(evolution).isEqualTo(new RosterEvolution("Reds", SQUAD, List.of(EVOLVED), List.of(RETIRED),
                List.of(), List.of(ARRIVED)));
    }

    @Test
    void missingReleasedPlayersAreRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new RosterEvolution("Reds", SQUAD, List.of(), List.of(), null, List.of()))
                .withMessageContaining("released");
    }

    @Test
    void aMissingPartIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new RosterEvolution(null, SQUAD, List.of(), List.of(), List.of()));
        assertThatNullPointerException()
                .isThrownBy(() -> new RosterEvolution("Reds", null, List.of(), List.of(), List.of()));
        assertThatNullPointerException()
                .isThrownBy(() -> new RosterEvolution("Reds", SQUAD, null, List.of(), List.of()));
        assertThatNullPointerException()
                .isThrownBy(() -> new RosterEvolution("Reds", SQUAD, List.of(), null, List.of()));
        assertThatNullPointerException()
                .isThrownBy(() -> new RosterEvolution("Reds", SQUAD, List.of(), List.of(), null));
    }
}
