package org.tasktelemetry.matchsimulator.narration.field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.narration.NarrationEvents;

class PitchSceneTest {

    private static final PitchPoint CENTRE = new PitchPoint(0.5, 0.5);
    private static final FieldPlayer HOME_ROSSI = fieldPlayer("Rossi", MatchSide.HOME);
    private static final FieldPlayer AWAY_ROSSI = fieldPlayer("Rossi", MatchSide.AWAY);
    private static final FieldPlayer HOME_BIANCHI = fieldPlayer("Bianchi", MatchSide.HOME);

    @Test
    void aSceneWithASinglePlayerAndNoHolderIsValid() {
        PitchScene scene = new PitchScene(List.of(spot(HOME_ROSSI)), CENTRE, Optional.empty());

        assertThat(scene.players()).hasSize(1);
        assertThat(scene.holder()).isEmpty();
    }

    @Test
    void theBallCanSitOnTheEdgeOfThePitch() {
        PitchPoint onTheGoalLine = new PitchPoint(0.5, 1.0);

        PitchScene scene = new PitchScene(List.of(spot(HOME_ROSSI)), onTheGoalLine, Optional.empty());

        assertThat(scene.ball()).isEqualTo(onTheGoalLine);
    }

    @Test
    void thePlayersKeepTheOrderTheyWerePassedInAndCannotBeChanged() {
        List<PlayerSpot> spots = new ArrayList<>(List.of(spot(HOME_BIANCHI), spot(HOME_ROSSI)));

        PitchScene scene = new PitchScene(spots, CENTRE, Optional.empty());
        spots.clear();

        assertThat(scene.players()).containsExactly(spot(HOME_BIANCHI), spot(HOME_ROSSI));
        assertThatThrownBy(() -> scene.players().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void thePositionOfAPlayerIsFoundAndTheOneOfAnAbsentPlayerIsEmpty() {
        PitchPoint rossiPosition = new PitchPoint(0.2, 0.3);
        PlayerSpot rossi = new PlayerSpot(HOME_ROSSI, rossiPosition);
        PitchScene scene = new PitchScene(List.of(rossi), CENTRE, Optional.empty());

        assertThat(scene.positionOf(HOME_ROSSI)).contains(rossiPosition);
        assertThat(scene.positionOf(HOME_BIANCHI)).isEmpty();
    }

    @Test
    void theSamePlayerRepeatedIsRefused() {
        List<PlayerSpot> twice = List.of(spot(HOME_ROSSI), new PlayerSpot(HOME_ROSSI, new PitchPoint(0.1, 0.1)));

        assertThatThrownBy(() -> new PitchScene(twice, CENTRE, Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theSamePlayerInTheHomeAndInTheAwaySquadIsAllowedAndTheTwoAreTold() {
        PitchPoint homePosition = new PitchPoint(0.2, 0.2);
        PitchPoint awayPosition = new PitchPoint(0.8, 0.8);
        List<PlayerSpot> both = List.of(new PlayerSpot(HOME_ROSSI, homePosition),
                new PlayerSpot(AWAY_ROSSI, awayPosition));

        PitchScene scene = new PitchScene(both, CENTRE, Optional.empty());

        assertThat(scene.positionOf(HOME_ROSSI)).contains(homePosition);
        assertThat(scene.positionOf(AWAY_ROSSI)).contains(awayPosition);
    }

    @Test
    void aSquadOfElevenIsAllowedAndATwelfthPlayerOfTheSameSquadIsRefused() {
        List<PlayerSpot> eleven = homeSquadOf(11);
        List<PlayerSpot> twelve = homeSquadOf(12);

        assertThat(new PitchScene(eleven, CENTRE, Optional.empty()).players()).hasSize(11);
        assertThatThrownBy(() -> new PitchScene(twelve, CENTRE, Optional.empty()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("HOME");
    }

    @Test
    void elevenPlayersPerSquadAreAllowedInTheSameScene() {
        List<PlayerSpot> both = new ArrayList<>(homeSquadOf(11));
        both.addAll(awaySquadOf(11));

        PitchScene scene = new PitchScene(both, CENTRE, Optional.empty());

        assertThat(scene.players()).hasSize(22);
    }

    @Test
    void theHolderMustBeAmongThePlayersOfTheScene() {
        List<PlayerSpot> onlyRossi = List.of(spot(HOME_ROSSI));

        PitchScene withHolder = new PitchScene(onlyRossi, CENTRE, Optional.of(HOME_ROSSI));

        assertThat(withHolder.holder()).contains(HOME_ROSSI);
        assertThatThrownBy(() -> new PitchScene(onlyRossi, CENTRE, Optional.of(HOME_BIANCHI)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theHolderIsIdentifiedWithItsSquadSoTheSameNameOnTheOtherSideIsNotAmongThePlayers() {
        List<PlayerSpot> onlyHomeRossi = List.of(spot(HOME_ROSSI));

        assertThatThrownBy(() -> new PitchScene(onlyHomeRossi, CENTRE, Optional.of(AWAY_ROSSI)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void twoScenesBuiltFromTheSameValuesAreEqual() {
        PitchScene first = new PitchScene(List.of(spot(HOME_ROSSI)), CENTRE, Optional.of(HOME_ROSSI));
        PitchScene second = new PitchScene(List.of(spot(HOME_ROSSI)), CENTRE, Optional.of(HOME_ROSSI));

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
    }

    private static List<PlayerSpot> homeSquadOf(int size) {
        return squadOf(MatchSide.HOME, size);
    }

    private static List<PlayerSpot> awaySquadOf(int size) {
        return squadOf(MatchSide.AWAY, size);
    }

    private static List<PlayerSpot> squadOf(MatchSide side, int size) {
        List<PlayerSpot> squad = new ArrayList<>();
        for (int number = 1; number <= size; number++) {
            FieldPlayer player = fieldPlayer("Player " + number, side);
            squad.add(spot(player));
        }
        return squad;
    }

    private static PlayerSpot spot(FieldPlayer player) {
        return new PlayerSpot(player, CENTRE);
    }

    private static FieldPlayer fieldPlayer(String name, MatchSide side) {
        Player player = NarrationEvents.player(name, Role.MIDFIELDER);
        return new FieldPlayer(player, side);
    }
}
