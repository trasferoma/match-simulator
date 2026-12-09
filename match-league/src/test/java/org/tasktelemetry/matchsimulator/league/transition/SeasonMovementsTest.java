package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class SeasonMovementsTest {

    private static TeamMovement promoted(String team, int position) {
        return new TeamMovement(team, "B", "A", position, MovementKind.PROMOTED);
    }

    private static TeamMovement relegated(String team, int position) {
        return new TeamMovement(team, "A", "B", position, MovementKind.RELEGATED);
    }

    @Test
    void movementOfFindsTheTeamAndIsEmptyForWhoDoesNotMove() {
        SeasonMovements movements = new SeasonMovements(List.of(relegated("X", 20), promoted("Y", 1)));

        assertThat(movements.movementOf("Y")).contains(promoted("Y", 1));
        assertThat(movements.movementOf("X")).hasValueSatisfying(
                movement -> assertThat(movement.kind()).isEqualTo(MovementKind.RELEGATED));
        assertThat(movements.movementOf("Z")).isEmpty();
    }

    @Test
    void theListIsCopiedAndNotModifiable() {
        List<TeamMovement> source = new ArrayList<>(List.of(promoted("Y", 1)));
        SeasonMovements movements = new SeasonMovements(source);
        source.add(relegated("X", 20));

        assertThat(movements.movements()).hasSize(1);
        assertThatThrownBy(() -> movements.movements().add(relegated("X", 20)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void aTeamWithTwoMovementsIsRejected() {
        assertThatThrownBy(() -> new SeasonMovements(List.of(promoted("Y", 1), relegated("Y", 19))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a team has one movement per season, repeated: Y");
    }

    @Test
    void theOrderOfTheMovementsIsPreserved() {
        SeasonMovements movements = new SeasonMovements(
                List.of(relegated("X", 20), relegated("W", 19), promoted("Y", 1), promoted("Z", 2)));

        assertThat(movements.movements())
                .extracting(TeamMovement::teamName)
                .containsExactly("X", "W", "Y", "Z");
    }

    @Test
    void aMovementKindMustMatchTheDivisionChange() {
        assertThatThrownBy(() -> new TeamMovement("Y", "B", "B", 1, MovementKind.PROMOTED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a PROMOTED movement changes the division, found B to B");
        assertThatThrownBy(() -> new TeamMovement("Y", "B", "A", 1, MovementKind.STAYED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a STAYED movement keeps the division, found B to A");
    }

    @Test
    void aMovementNeedsNamesAndAPositionFromOne() {
        assertThatThrownBy(() -> new TeamMovement(" ", "B", "A", 1, MovementKind.PROMOTED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("movement team name must not be blank");
        assertThatThrownBy(() -> new TeamMovement("Y", "B", "A", 0, MovementKind.PROMOTED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("movement final position is numbered from 1, found 0");
    }
}
