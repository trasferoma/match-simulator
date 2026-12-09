package org.tasktelemetry.matchsimulator.coach.lineup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class DraftTeamBuilderTest {

    private static final Formation FOUR_FOUR_TWO = new Formation(4, 4, 2, 0);

    private final DraftTeamBuilder builder = new DraftTeamBuilder();
    private final Squad squad = TestSquads.fullSquad("A", 60);

    private Player player(String name) {
        return squad.players().stream()
                .filter(candidate -> candidate.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    private List<String> namesOf(List<Player> players) {
        return players.stream()
                .map(Player::name)
                .toList();
    }

    private LineupDraft draftWithOutOfPositionLetters() {
        List<Player> reversedRoster = new ArrayList<>(squad.players());
        Collections.reverse(reversedRoster);
        Map<String, LineupLetter> letters = Map.ofEntries(
                Map.entry("A-gk1", LineupLetter.GOALKEEPER),
                Map.entry("A-d1", LineupLetter.DEFENDER),
                Map.entry("A-d2", LineupLetter.DEFENDER),
                Map.entry("A-d3", LineupLetter.DEFENDER),
                Map.entry("A-m1", LineupLetter.DEFENDER),
                Map.entry("A-m2", LineupLetter.MIDFIELDER),
                Map.entry("A-m3", LineupLetter.MIDFIELDER),
                Map.entry("A-m4", LineupLetter.MIDFIELDER),
                Map.entry("A-m5", LineupLetter.MIDFIELDER),
                Map.entry("A-f1", LineupLetter.FORWARD),
                Map.entry("A-f2", LineupLetter.FORWARD),
                Map.entry("A-gk2", LineupLetter.RESERVE),
                Map.entry("A-d4", LineupLetter.RESERVE),
                Map.entry("A-d5", LineupLetter.RESERVE),
                Map.entry("A-f3", LineupLetter.RESERVE));
        LineupDraft draft = LineupDraft.empty(FOUR_FOUR_TWO, TestDrafts.RESERVES);
        for (Player candidate : reversedRoster) {
            LineupLetter letter = letters.get(candidate.name());
            if (letter != null) {
                draft = draft.withLetter(candidate, letter);
            }
        }
        return draft;
    }

    @Test
    void startersAndBenchFollowTheRosterOrderWhateverTheOrderOfTheLetters() {
        LineupDraft draft = draftWithOutOfPositionLetters();

        Team team = builder.build(squad, List.of(), draft, PlayStyle.BALANCED);

        assertThat(namesOf(team.starters())).containsExactly("A-gk1", "A-d1", "A-d2", "A-d3", "A-m1", "A-m2", "A-m3",
                "A-m4", "A-m5", "A-f1", "A-f2");
        assertThat(namesOf(team.bench())).containsExactly("A-gk2", "A-d4", "A-d5", "A-f3");
    }

    @Test
    void aStarterWithTheLetterOfAnotherSectorStartsInThatSector() {
        LineupDraft draft = draftWithOutOfPositionLetters();

        Team team = builder.build(squad, List.of(), draft, PlayStyle.BALANCED);

        assertThat(team.startingSectors()).containsOnlyKeys(player("A-m1"))
                .containsEntry(player("A-m1"), Role.DEFENDER);
        assertThat(team.sectorOfStarter(player("A-m1"))).isEqualTo(Role.DEFENDER);
        assertThat(team.sectorOfStarter(player("A-d1"))).isEqualTo(Role.DEFENDER);
    }

    @Test
    void anOutfieldPlayerWithTheGoalkeeperLetterAndAGoalkeeperWithAnOutfieldLetterAreRecorded() {
        LineupDraft draft = TestDrafts.naturalDraft(squad.players(), FOUR_FOUR_TWO)
                .withoutLetter(player("A-d1"))
                .withLetter(player("A-gk1"), LineupLetter.DEFENDER)
                .withLetter(player("A-d1"), LineupLetter.GOALKEEPER);

        Team team = builder.build(squad, List.of(), draft, PlayStyle.BALANCED);

        assertThat(team.sectorOfStarter(player("A-gk1"))).isEqualTo(Role.DEFENDER);
        assertThat(team.sectorOfStarter(player("A-d1"))).isEqualTo(Role.GOALKEEPER);
        assertThat(team.startingSectors()).hasSize(2);
    }

    @Test
    void aDraftWithOnlyNaturalLettersHasNoStartingSectorsAndTheReservesAreTheBench() {
        LineupDraft draft = TestDrafts.naturalDraft(squad.players(), FOUR_FOUR_TWO);

        Team team = builder.build(squad, List.of(), draft, PlayStyle.BALANCED);

        assertThat(team.startingSectors()).isEmpty();
        assertThat(team.bench()).hasSize(TestDrafts.RESERVES);
        assertThat(team.name()).isEqualTo("A");
    }

    @Test
    void theTeamTakesTheGivenStyle() {
        LineupDraft draft = TestDrafts.naturalDraft(squad.players(), FOUR_FOUR_TWO);

        Team team = builder.build(squad, List.of(), draft, PlayStyle.ATTACKING);

        assertThat(team.style()).isEqualTo(PlayStyle.ATTACKING);
    }

    @Test
    void aDraftWithAMissingLetterIsRejected() {
        LineupDraft complete = TestDrafts.naturalDraft(squad.players(), FOUR_FOUR_TWO);
        LineupDraft incomplete = complete.withoutLetter(player("A-d1"));

        assertThatThrownBy(() -> builder.build(squad, List.of(), incomplete, PlayStyle.BALANCED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not complete");
    }

    @Test
    void aDraftWithLettersOnUnavailablePlayersIsRejectedNamingThem() {
        LineupDraft draft = TestDrafts.naturalDraft(squad.players(), FOUR_FOUR_TWO);
        List<Player> unavailable = List.of(player("A-d1"));

        assertThatThrownBy(() -> builder.build(squad, unavailable, draft, PlayStyle.BALANCED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unavailable")
                .hasMessageContaining("A-d1");
    }

    @Test
    void aDraftWithLettersOnPlayersOutsideTheSquadIsRejectedNamingThem() {
        Squad other = TestSquads.fullSquad("B", 60);
        LineupDraft draft = TestDrafts.naturalDraft(other.players(), FOUR_FOUR_TWO);

        assertThatThrownBy(() -> builder.build(squad, List.of(), draft, PlayStyle.BALANCED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("outside the squad")
                .hasMessageContaining("B-gk1");
    }

    @Test
    void aDraftOfAnotherFormationBuildsItsTeam() {
        Formation threeFiveTwo = new Formation(3, 5, 2, 1);
        LineupDraft draft = TestDrafts.naturalDraft(squad.players(), threeFiveTwo);

        Team team = builder.build(squad, List.of(), draft, PlayStyle.POSSESSION);

        assertThat(team.starters()).hasSize(Team.STARTERS_COUNT);
    }
}
