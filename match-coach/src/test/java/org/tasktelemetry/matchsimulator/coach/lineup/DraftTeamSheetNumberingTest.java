package org.tasktelemetry.matchsimulator.coach.lineup;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.ScenarioTeams;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.SheetPlayer;
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet;
import org.tasktelemetry.matchsimulator.coach.human.TeamSheetReader;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class DraftTeamSheetNumberingTest {

    private static final Formation FOUR_FOUR_TWO = new Formation(4, 4, 2, 0);

    private final CoachConfig config = CoachConfig.defaults();
    private final LineupChoice choice = new LineupChoice(config);
    private final TeamSheetReader reader = new TeamSheetReader(config);
    private final Squad opponent = TestSquads.fullSquad("B", 60);
    private final Squad shuffledSquad = shuffled(TestSquads.fullSquad("A", 60));

    @Test
    void aHumanLineupOnASquadWithTheKeeperInTheMiddleNumbersTheKeeperOneAndTheStartersByDepartment() {
        LineupDraft draft = TestDrafts.naturalDraft(shuffledSquad.players(), FOUR_FOUR_TWO);
        SideSelection selection = SideSelection.chosen(List.of(), draft);

        TeamSheet sheet = sheetOf(selection);

        assertNumberedByDepartment(sheet);
    }

    @Test
    void theAutomaticCoachOnTheSameSquadNumbersTheKeeperOneAndTheStartersByDepartment() {
        TeamSheet sheet = sheetOf(SideSelection.free());

        assertNumberedByDepartment(sheet);
    }

    private TeamSheet sheetOf(SideSelection selection) {
        PreMatchDecision decision = choice.decide(shuffledSquad, opponent, MatchSide.HOME, selection);
        Team opposingTeam = ScenarioTeams.fourFourTwo("B", PlayStyle.BALANCED);
        return reader.start(MatchSide.HOME, decision, opposingTeam);
    }

    private static void assertNumberedByDepartment(TeamSheet sheet) {
        List<SheetPlayer> players = sheet.players();
        assertThat(players.get(0).number()).isEqualTo(1);
        assertThat(players.get(0).player().role()).isEqualTo(Role.GOALKEEPER);
        assertThat(players.subList(0, 11)).extracting(SheetPlayer::sector)
                .isSortedAccordingTo(Comparator.naturalOrder());
        assertThat(players.subList(11, players.size())).extracting(player -> player.player().role())
                .isSortedAccordingTo(Comparator.naturalOrder());
    }

    private static Squad shuffled(Squad squad) {
        List<Player> reversed = new ArrayList<>(squad.players());
        Collections.reverse(reversed);
        return TestSquads.squad(squad.name(), reversed);
    }
}
