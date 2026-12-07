package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class LeagueViewsTest {

    @Test
    void homeViewRejectsEveryNullText() {
        assertThatNullPointerException()
                .isThrownBy(() -> new LeagueHomeView(null, "Giornata 1", "Prossima partita", false))
                .withMessageContaining("team name");
        assertThatNullPointerException()
                .isThrownBy(() -> new LeagueHomeView("Rossi", null, "Prossima partita", false))
                .withMessageContaining("round heading");
        assertThatNullPointerException()
                .isThrownBy(() -> new LeagueHomeView("Rossi", "Giornata 1", null, false))
                .withMessageContaining("next match line");
    }

    @Test
    void standingsLineRejectsANullTeamName() {
        assertThatNullPointerException()
                .isThrownBy(() -> line(null, false))
                .withMessageContaining("team name");
    }

    @Test
    void standingsViewCopiesItsLinesAndKeepsTheirOrder() {
        List<StandingsLineView> lines = new ArrayList<>(List.of(line("Rossi", true), line("Verdi", false)));

        StandingsView view = new StandingsView("Serie A", lines);
        lines.clear();

        assertThat(view.lines()).extracting(StandingsLineView::teamName).containsExactly("Rossi", "Verdi");
        assertThatThrownBy(() -> view.lines().add(line("Blu", false)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void standingsViewRejectsNullTitleAndNullLines() {
        assertThatNullPointerException().isThrownBy(() -> new StandingsView(null, List.of()));
        assertThatNullPointerException().isThrownBy(() -> new StandingsView("Serie A", null));
    }

    @Test
    void standingsBoardCopiesItsTablesAndAcceptsTheirIndexes() {
        List<StandingsView> tables = new ArrayList<>(List.of(table("Serie A"), table("Serie B")));

        StandingsBoardView board = new StandingsBoardView(tables, 1);
        tables.clear();

        assertThat(board.tables()).extracting(StandingsView::title).containsExactly("Serie A", "Serie B");
        assertThat(board.userTableIndex()).isEqualTo(1);
        assertThatThrownBy(() -> board.tables().add(table("Serie C")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void standingsBoardRejectsAnIndexOutsideItsTables() {
        List<StandingsView> tables = List.of(table("Serie A"), table("Serie B"));

        assertThatIllegalArgumentException().isThrownBy(() -> new StandingsBoardView(tables, -1));
        assertThatIllegalArgumentException().isThrownBy(() -> new StandingsBoardView(tables, 2));
        assertThatIllegalArgumentException().isThrownBy(() -> new StandingsBoardView(List.of(), 0));
    }

    @Test
    void standingsBoardRejectsNullTables() {
        assertThatNullPointerException().isThrownBy(() -> new StandingsBoardView(null, 0));
    }

    @Test
    void teamChoiceViewsCopyTheirListsAndKeepTheirOrder() {
        List<TeamChoiceLineView> teams = new ArrayList<>(List.of(choiceLine("Rossi"), choiceLine("Verdi")));
        TeamChoiceGroupView group = new TeamChoiceGroupView("Serie A", teams);
        teams.clear();
        List<TeamChoiceGroupView> groups = new ArrayList<>(List.of(group));

        TeamChoiceView view = new TeamChoiceView(groups);
        groups.clear();

        assertThat(view.groups()).containsExactly(group);
        assertThat(group.teams()).extracting(TeamChoiceLineView::teamName).containsExactly("Rossi", "Verdi");
        assertThatThrownBy(() -> group.teams().add(choiceLine("Blu")))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> view.groups().add(group)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void teamChoiceViewsRejectNulls() {
        assertThatNullPointerException().isThrownBy(() -> new TeamChoiceView(null));
        assertThatNullPointerException().isThrownBy(() -> new TeamChoiceGroupView(null, List.of()));
        assertThatNullPointerException().isThrownBy(() -> new TeamChoiceGroupView("Serie A", null));
        assertThatNullPointerException().isThrownBy(() -> new TeamChoiceLineView(null, "Media", "Salvezza"));
        assertThatNullPointerException().isThrownBy(() -> new TeamChoiceLineView("Rossi", null, "Salvezza"));
        assertThatNullPointerException().isThrownBy(() -> new TeamChoiceLineView("Rossi", "Media", null));
    }

    @Test
    void squadViewCopiesItsPlayersAndKeepsTheirOrder() {
        List<SquadPlayerView> players = new ArrayList<>(List.of(player("Bianchi", 5), player("Neri", 1)));

        SquadView view = squad(players, 5);
        players.clear();

        assertThat(view.players()).extracting(SquadPlayerView::name).containsExactly("Bianchi", "Neri");
        assertThatThrownBy(() -> view.players().add(player("Gialli", 3)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void squadPlayerAcceptsTheStarsFromOneToTheMaximum() {
        assertThat(squad(List.of(player("Bianchi", 1), player("Neri", 5)), 5).players()).hasSize(2);
    }

    @Test
    void squadPlayerRejectsLessThanOneStar() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> player("Bianchi", 0))
                .withMessageContaining("Bianchi");
    }

    @Test
    void squadPlayerRejectsANegativeRosterIndex() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new SquadPlayerView("Bianchi", "Portiere", 3, -1))
                .withMessageContaining("Bianchi");
    }

    @Test
    void squadViewRejectsAPlayerWithMoreStarsThanTheMaximum() {
        List<SquadPlayerView> players = List.of(player("Bianchi", 6));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> squad(players, 5))
                .withMessageContaining("Bianchi");
    }

    @Test
    void squadViewsRejectNulls() {
        assertThatNullPointerException().isThrownBy(() -> new SquadView(null, "Allenatore", "Salvezza", 5, List.of()));
        assertThatNullPointerException().isThrownBy(() -> new SquadView("Rossi", null, "Salvezza", 5, List.of()));
        assertThatNullPointerException().isThrownBy(() -> new SquadView("Rossi", "Allenatore", null, 5, List.of()));
        assertThatNullPointerException().isThrownBy(() -> new SquadView("Rossi", "Allenatore", "Salvezza", 5, null));
        assertThatNullPointerException().isThrownBy(() -> new SquadPlayerView(null, "Portiere", 3, 0));
        assertThatNullPointerException().isThrownBy(() -> new SquadPlayerView("Bianchi", null, 3, 0));
    }

    private static StandingsLineView line(String teamName, boolean userTeam) {
        return new StandingsLineView(1, teamName, 2, 1, 1, 0, 3, 1, 4, userTeam);
    }

    private static StandingsView table(String title) {
        return new StandingsView(title, List.of(line("Rossi", true)));
    }

    private static TeamChoiceLineView choiceLine(String teamName) {
        return new TeamChoiceLineView(teamName, "Media", "Salvezza");
    }

    private static SquadPlayerView player(String name, int stars) {
        return new SquadPlayerView(name, "Portiere", stars, 0);
    }

    private static SquadView squad(List<SquadPlayerView> players, int maxStars) {
        return new SquadView("Rossi", "Allenatore: Gialli", "Salvezza", maxStars, players);
    }
}
