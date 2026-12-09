package org.tasktelemetry.matchsimulator.coach.lineup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.config.FormationCatalog;
import org.tasktelemetry.matchsimulator.coach.lineup.FallbackStarterPicker.FallbackStarters;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class FallbackStarterPickerTest {

    private static final int MOVEMENT = 50;

    private final RosterRanking ranking = new RosterRanking();
    private final FallbackStarterPicker picker = pickerOver(FormationCatalog.defaults());

    private FallbackStarterPicker pickerOver(FormationCatalog catalog) {
        return new FallbackStarterPicker(catalog, new StarterPicker(ranking), ranking);
    }

    private Player player(String name, Role role, int movement, int goalkeeping) {
        PlayerAttributes attributes = new PlayerAttributes(movement, movement, movement, movement, movement,
                movement, movement, goalkeeping, 50);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }

    private List<Player> group(String prefix, Role role, int count) {
        List<Player> players = new ArrayList<>();
        for (int index = 1; index <= count; index++) {
            players.add(player(prefix + index, role, MOVEMENT, 1));
        }
        return players;
    }

    private List<Player> roster(List<Player> goalkeepers, int defenders, int midfielders, int forwards) {
        List<Player> players = new ArrayList<>(goalkeepers);
        players.addAll(group("d", Role.DEFENDER, defenders));
        players.addAll(group("m", Role.MIDFIELDER, midfielders));
        players.addAll(group("f", Role.FORWARD, forwards));
        return players;
    }

    private List<String> namesOf(List<Player> players) {
        return players.stream()
                .map(Player::name)
                .toList();
    }

    @Test
    void withoutGoalkeepersTheBestInGoalOfTheRemainingPlayersGoesInGoalInTheFormationClosestToTheGrade() {
        List<Player> available = new ArrayList<>(group("d", Role.DEFENDER, 6));
        available.set(0, player("d1", Role.DEFENDER, MOVEMENT, 99));
        available.addAll(group("m", Role.MIDFIELDER, 6));
        available.addAll(group("f", Role.FORWARD, 3));
        available.add(player("f4", Role.FORWARD, MOVEMENT, 90));

        FallbackStarters starters = picker.pick(available, 0);

        assertThat(starters.formation().label()).isEqualTo("4-4-2");
        assertThat(namesOf(starters.starters()))
                .containsExactly("d1", "d2", "d3", "d4", "m1", "m2", "m3", "m4", "f1", "f2", "f4");
        assertThat(starters.startingSectors()).containsOnlyKeys(available.getLast())
                .containsEntry(available.getLast(), Role.GOALKEEPER);
    }

    @Test
    void theFormationWithTheFewestOutOfPositionPlayersBeatsTheClosestGrade() {
        List<Player> available = roster(List.of(player("g1", Role.GOALKEEPER, 1, 50)), 3, 6, 1);

        FallbackStarters starters = picker.pick(available, 2);

        assertThat(starters.formation().label()).isEqualTo("3-5-2");
        assertThat(starters.startingSectors()).hasSize(1);
    }

    @Test
    void withTheSameOutOfPositionPlayersTheClosestGradeDecidesThenTheCatalogOrder() {
        List<Player> available = roster(List.of(player("g1", Role.GOALKEEPER, 1, 50)), 3, 6, 1);
        Formation fourFiveOne = new Formation(4, 5, 1, -1);
        Formation threeFiveTwo = new Formation(3, 5, 2, 1);
        FallbackStarterPicker fourFiveOneFirst = pickerOver(new FormationCatalog(List.of(fourFiveOne, threeFiveTwo)));
        FallbackStarterPicker threeFiveTwoFirst = pickerOver(new FormationCatalog(List.of(threeFiveTwo, fourFiveOne)));

        FallbackStarters first = fourFiveOneFirst.pick(available, 0);
        FallbackStarters second = threeFiveTwoFirst.pick(available, 0);

        assertThat(first.formation()).isEqualTo(fourFiveOne);
        assertThat(second.formation()).isEqualTo(threeFiveTwo);
    }

    @Test
    void theEmptyPlacesAreFilledByTheBestOfTheOutfieldPlayersLeftOver() {
        List<Player> available = new ArrayList<>();
        available.add(player("g1", Role.GOALKEEPER, 1, 50));
        available.addAll(group("d", Role.DEFENDER, 3));
        available.add(player("m1", Role.MIDFIELDER, 90, 1));
        available.add(player("m2", Role.MIDFIELDER, 85, 1));
        available.add(player("m3", Role.MIDFIELDER, 80, 1));
        available.add(player("m4", Role.MIDFIELDER, 75, 1));
        available.add(player("m5", Role.MIDFIELDER, 60, 1));
        available.add(player("m6", Role.MIDFIELDER, 55, 1));
        available.addAll(group("f", Role.FORWARD, 1));
        FallbackStarterPicker onlyTheFourFourTwo = pickerOver(new FormationCatalog(List.of(new Formation(4, 4, 2, 0))));

        FallbackStarters starters = onlyTheFourFourTwo.pick(available, 0);

        assertThat(starters.startingSectors().keySet()).extracting(Player::name).containsExactly("m5", "m6");
        assertThat(starters.startingSectors().values()).containsExactly(Role.DEFENDER, Role.FORWARD);
        assertThat(starters.starters()).hasSize(Team.STARTERS_COUNT);
    }

    @Test
    void sparedGoalkeepersFillTheEmptyPlacesWhenNoOutfieldPlayerIsLeft() {
        List<Player> goalkeepers = List.of(player("g1", Role.GOALKEEPER, 1, 80), player("g2", Role.GOALKEEPER, 1, 70),
                player("g3", Role.GOALKEEPER, 1, 60));
        List<Player> available = roster(goalkeepers, 3, 3, 2);

        FallbackStarters starters = picker.pick(available, 0);

        assertThat(starters.starters()).hasSize(Team.STARTERS_COUNT);
        assertThat(starters.startingSectors().keySet()).allMatch(player -> player.role() == Role.GOALKEEPER);
        assertThatCode(() -> new Team("T", PlayStyle.BALANCED, starters.starters(), List.of(),
                starters.startingSectors())).doesNotThrowAnyException();
    }

    @Test
    void theStartersAreAlwaysInRosterOrderAndFormATeamTheEngineAccepts() {
        List<Player> available = roster(List.of(), 6, 6, 5);

        FallbackStarters starters = picker.pick(available, 1);

        assertThat(starters.starters()).isSortedAccordingTo(
                (first, second) -> Integer.compare(available.indexOf(first), available.indexOf(second)));
        assertThatCode(() -> new Team("T", PlayStyle.BALANCED, starters.starters(), List.of(),
                starters.startingSectors())).doesNotThrowAnyException();
    }
}
