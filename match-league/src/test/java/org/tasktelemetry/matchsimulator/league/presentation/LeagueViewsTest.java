package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;

class LeagueViewsTest {

    @Test
    void homeViewRejectsEveryNullText() {
        assertThatNullPointerException()
                .isThrownBy(() -> new LeagueHomeView(null, "Giornata 1", "Prossima partita", false, "", false, "", "",
                        false, "Verdi", "Obiettivo"))
                .withMessageContaining("team name");
        assertThatNullPointerException()
                .isThrownBy(() -> new LeagueHomeView("Rossi", null, "Prossima partita", false, "", false, "", "",
                        false, "Verdi", "Obiettivo"))
                .withMessageContaining("round heading");
        assertThatNullPointerException()
                .isThrownBy(() -> new LeagueHomeView("Rossi", "Giornata 1", null, false, "", false, "", "", false,
                        "Verdi", "Obiettivo"))
                .withMessageContaining("next match line");
        assertThatNullPointerException()
                .isThrownBy(() -> new LeagueHomeView("Rossi", "Giornata 1", "Prossima partita", false, null, false,
                        "", "", false, "Verdi", "Obiettivo"))
                .withMessageContaining("lineup line");
        assertThatNullPointerException()
                .isThrownBy(() -> new LeagueHomeView("Rossi", "Giornata 1", "Prossima partita", false, "", false, null,
                        "", false, "Verdi", "Obiettivo"))
                .withMessageContaining("cup line");
        assertThatNullPointerException()
                .isThrownBy(() -> new LeagueHomeView("Rossi", "Giornata 1", "Prossima partita", false, "", false, "",
                        null, false, "Verdi", "Obiettivo"))
                .withMessageContaining("standings line");
        assertThatNullPointerException()
                .isThrownBy(() -> new LeagueHomeView("Rossi", "Giornata 1", "Prossima partita", false, "", false, "",
                        "", false, null, "Obiettivo"))
                .withMessageContaining("opponent name");
        assertThatNullPointerException()
                .isThrownBy(() -> new LeagueHomeView("Rossi", "Giornata 1", "Prossima partita", false, "", false, "",
                        "", false, "Verdi", null))
                .withMessageContaining("objective line");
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
    void squadViewCopiesItsGroupsAndTheirPlayersAndKeepsTheirOrder() {
        List<SquadPlayerView> players = new ArrayList<>(List.of(player("Bianchi", 5), player("Neri", 1)));
        SquadGroupView group = new SquadGroupView("Portieri", players);
        List<SquadGroupView> groups = new ArrayList<>(List.of(group));

        SquadView view = new SquadView("Rossi", "Allenatore: Gialli", "Salvezza", 5, groups);
        players.clear();
        groups.clear();

        assertThat(view.groups()).containsExactly(group);
        assertThat(group.players()).extracting(SquadPlayerView::name).containsExactly("Bianchi", "Neri");
        assertThatThrownBy(() -> group.players().add(player("Gialli", 3)))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> view.groups().add(group)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void squadPlayerAcceptsTheStarsFromOneToTheMaximum() {
        assertThat(squad(List.of(player("Bianchi", 1), player("Neri", 5)), 5).groups().get(0).players()).hasSize(2);
    }

    @Test
    void squadPlayerRejectsLessThanOneStar() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> player("Bianchi", 0))
                .withMessageContaining("Bianchi");
    }

    @Test
    void squadPlayerRejectsANegativeIndex() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> playerAt(-1, "Bianchi"))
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
        assertThatNullPointerException().isThrownBy(() -> new SquadGroupView(null, List.of()));
        assertThatNullPointerException().isThrownBy(() -> new SquadGroupView("Portieri", null));
        assertThatNullPointerException()
                .isThrownBy(() -> new SquadPlayerView(0, null, "Portiere", 3, "", false, "", true, false));
        assertThatNullPointerException()
                .isThrownBy(() -> new SquadPlayerView(0, "Bianchi", null, 3, "", false, "", true, false));
        assertThatNullPointerException()
                .isThrownBy(() -> new SquadPlayerView(0, "Bianchi", "Portiere", 3, null, false, "", true, false));
        assertThatNullPointerException()
                .isThrownBy(() -> new SquadPlayerView(0, "Bianchi", "Portiere", 3, "", false, null, true, false));
    }

    @Test
    void lineupViewsCopyTheirListsAndRejectNulls() {
        List<FormationOptionView> formations = new ArrayList<>(List.of(new FormationOptionView(0, "4-4-2", true)));
        List<LineupButtonView> buttons = new ArrayList<>(
                List.of(new LineupButtonView(LineupLetter.GOALKEEPER, "P 0/1", true, false)));
        List<SquadGroupView> groups = new ArrayList<>(List.of(new SquadGroupView("Portieri", List.of())));

        List<StyleOptionView> styles = new ArrayList<>(List.of(new StyleOptionView(0, "Automatico", true)));

        LineupView view = new LineupView(formations, styles, buttons, groups, 5, false, "");
        formations.clear();
        styles.clear();
        buttons.clear();
        groups.clear();

        assertThat(view.formations()).hasSize(1);
        assertThat(view.styles()).hasSize(1);
        assertThat(view.buttons()).hasSize(1);
        assertThat(view.groups()).hasSize(1);
        assertThatThrownBy(() -> view.buttons().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatNullPointerException()
                .isThrownBy(() -> new LineupView(null, List.of(), List.of(), List.of(), 5, false, ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new LineupView(List.of(), null, List.of(), List.of(), 5, false, ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new LineupView(List.of(), List.of(), null, List.of(), 5, false, ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new LineupView(List.of(), List.of(), List.of(), null, 5, false, ""));
        assertThatNullPointerException()
                .isThrownBy(() -> new LineupView(List.of(), List.of(), List.of(), List.of(), 5, false, null));
        assertThatNullPointerException().isThrownBy(() -> new StyleOptionView(0, null, false));
        assertThatNullPointerException().isThrownBy(() -> new LineupButtonView(null, "P 0/1", true, false));
        assertThatNullPointerException()
                .isThrownBy(() -> new LineupButtonView(LineupLetter.GOALKEEPER, null, true, false));
        assertThatNullPointerException().isThrownBy(() -> new FormationOptionView(0, null, false));
    }

    @Test
    void aFormationOptionRejectsANegativeIndex() {
        assertThatIllegalArgumentException().isThrownBy(() -> new FormationOptionView(-1, "4-4-2", false));
    }

    @Test
    void cupBoardCopiesItsListsAndKeepsTheirOrder() {
        List<CupTurnView> turns = new ArrayList<>(List.of(cupTurn("Finale")));
        List<CupBracketColumnView> columns = new ArrayList<>(List.of(new CupBracketColumnView("Finale", List.of())));

        CupBoardView view = new CupBoardView("Coppa", "Turni", "Tabellone", CupViewMode.BRACKET, turns, columns);
        turns.clear();
        columns.clear();

        assertThat(view.turns()).extracting(CupTurnView::name).containsExactly("Finale");
        assertThat(view.bracketColumns()).extracting(CupBracketColumnView::name).containsExactly("Finale");
        assertThatThrownBy(() -> view.turns().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void cupBoardHasBracketColumnsOnlyInBracketMode() {
        List<CupBracketColumnView> columns = List.of(new CupBracketColumnView("Finale", List.of()));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CupBoardView("Coppa", "Turni", "Tabellone", CupViewMode.TABLE, List.of(),
                        columns));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CupBoardView("Coppa", "Turni", "Tabellone", CupViewMode.BRACKET, List.of(),
                        List.of()));
    }

    @Test
    void cupViewsRejectNulls() {
        assertThatNullPointerException()
                .isThrownBy(() -> new CupBoardView(null, "Turni", "Tabellone", CupViewMode.TABLE, List.of(), List.of()));
        assertThatNullPointerException()
                .isThrownBy(() -> new CupBoardView("Coppa", "Turni", "Tabellone", null, List.of(), List.of()));
        assertThatNullPointerException().isThrownBy(() -> new CupTurnView("Finale", null, "", List.of(), false));
        assertThatNullPointerException()
                .isThrownBy(() -> new CupTurnView("Finale", List.of(), null, List.of(), false));
        assertThatNullPointerException().isThrownBy(() -> new CupTurnView("Finale", List.of(), "", null, false));
        assertThatNullPointerException().isThrownBy(() -> new CupBracketColumnView("Finale", null));
        assertThatNullPointerException().isThrownBy(() -> new CupBracketSlotView.Played(null));
        assertThatNullPointerException().isThrownBy(() -> new CupTieView("a", "b", 1, 0, null, "a", false));
    }

    @Test
    void aSquadPlayerBuiltWithoutTheContractMarkHasAnEmptyOne() {
        SquadPlayerView view = new SquadPlayerView(0, "Bianchi", "Portiere", 3, "", false, "", true, false);

        assertThat(view.contractMark()).isEmpty();
    }

    @Test
    void aSquadPlayerKeepsItsContractMarkAndRefusesAMissingOne() {
        SquadPlayerView view = new SquadPlayerView(0, "Bianchi", "Portiere", 3, "", false, "", true, false, "C");

        assertThat(view.contractMark()).isEqualTo("C");
        assertThatNullPointerException()
                .isThrownBy(() -> new SquadPlayerView(0, "Bianchi", "Portiere", 3, "", false, "", true, false, null))
                .withMessageContaining("contract mark");
    }

    @Test
    void aPlayerDetailBuiltWithoutAContractHasNoContractView() {
        PlayerSkillView skill = new PlayerSkillView("Parate", 70, 100);
        PastRatingsView noPastRatings = PastRatingsView.none();

        PlayerDetailView view = new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave",
                List.of(skill), "Altre", List.of(), "", "", "", "", noPastRatings);

        assertThat(view.contract()).isEqualTo(ContractView.none());
    }

    @Test
    void aPlayerDetailKeepsItsContractViewAndRefusesAMissingOne() {
        PlayerSkillView skill = new PlayerSkillView("Parate", 70, 100);
        PastRatingsView noPastRatings = PastRatingsView.none();
        ContractView contract = new ContractView("420 mila l'anno, ancora 1 anno", "In scadenza", "", "", List.of(),
                false, "");

        PlayerDetailView view = new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave",
                List.of(skill), "Altre", List.of(), "", "", "", "", noPastRatings, contract);

        assertThat(view.contract()).isSameAs(contract);
        assertThatNullPointerException()
                .isThrownBy(() -> new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave",
                        List.of(skill), "Altre", List.of(), "", "", "", "", noPastRatings, null))
                .withMessageContaining("contract");
    }

    @Test
    void aPlayerDetailBuiltWithoutANegotiationHasNoNegotiationView() {
        PlayerSkillView skill = new PlayerSkillView("Parate", 70, 100);
        PastRatingsView noPastRatings = PastRatingsView.none();
        ContractView contract = ContractView.none();

        PlayerDetailView withContract = new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave",
                List.of(skill), "Altre", List.of(), "", "", "", "", noPastRatings, contract);
        PlayerDetailView withoutContract = new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave",
                List.of(skill), "Altre", List.of(), "", "", "", "", noPastRatings);

        assertThat(withContract.negotiation()).isEqualTo(NegotiationView.none());
        assertThat(withoutContract.negotiation()).isEqualTo(NegotiationView.none());
    }

    @Test
    void aPlayerDetailKeepsItsNegotiationViewAndRefusesAMissingOne() {
        PlayerSkillView skill = new PlayerSkillView("Parate", 70, 100);
        PastRatingsView noPastRatings = PastRatingsView.none();
        ContractView contract = ContractView.none();
        NegotiationView negotiation = new NegotiationView("Spazientito", "Chiede 900 mila l'anno", 2, List.of(),
                List.of(), List.of(), "", true, false, "");

        PlayerDetailView view = new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave",
                List.of(skill), "Altre", List.of(), "", "", "", "", noPastRatings, contract, negotiation);

        assertThat(view.negotiation()).isSameAs(negotiation);
        assertThatNullPointerException()
                .isThrownBy(() -> new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave",
                        List.of(skill), "Altre", List.of(), "", "", "", "", noPastRatings, contract, null))
                .withMessageContaining("negotiation");
    }

    @Test
    void aSeasonEvolutionBuiltWithoutReleasedPlayersHasNone() {
        SeasonEvolutionView view = new SeasonEvolutionView("Evoluzione", List.of(), "", 5, "Ritirati", List.of(),
                "Arrivati", List.of());

        assertThat(view.releasedTitle()).isEmpty();
        assertThat(view.released()).isEmpty();
    }

    @Test
    void aSeasonEvolutionCopiesItsReleasedLinesAndRefusesMissingOnes() {
        List<String> released = new ArrayList<>(List.of("Vecchi, difensore, 31 anni"));

        SeasonEvolutionView view = new SeasonEvolutionView("Evoluzione", List.of(), "", 5, "Ritirati", List.of(),
                "Arrivati", List.of(), "Lasciano", released);
        released.clear();

        assertThat(view.releasedTitle()).isEqualTo("Lasciano");
        assertThat(view.released()).containsExactly("Vecchi, difensore, 31 anni");
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonEvolutionView("Evoluzione", List.of(), "", 5, "Ritirati", List.of(),
                        "Arrivati", List.of(), null, List.of()))
                .withMessageContaining("released title");
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonEvolutionView("Evoluzione", List.of(), "", 5, "Ritirati", List.of(),
                        "Arrivati", List.of(), "Lasciano", null))
                .withMessageContaining("released lines");
    }

    @Test
    void aSeasonEvolutionBuiltWithoutSalesHasNoSoldTitleAndNoSoldLines() {
        SeasonEvolutionView view = new SeasonEvolutionView("Evoluzione", List.of(), "", 5, "Ritirati", List.of(),
                "Arrivati", List.of(), "Lasciano", List.of());

        assertThat(view.soldTitle()).isEmpty();
        assertThat(view.sold()).isEmpty();
    }

    @Test
    void aSeasonEvolutionCopiesItsSoldLinesAndRefusesMissingOnes() {
        List<String> sold = new ArrayList<>(List.of("Rossi: ceduto a Verdi per 1,3 mln"));

        SeasonEvolutionView view = new SeasonEvolutionView("Evoluzione", List.of(), "", 5, "Ritirati", List.of(),
                "Arrivati", List.of(), "Lasciano", List.of(), "Ceduti", sold);
        sold.clear();

        assertThat(view.soldTitle()).isEqualTo("Ceduti");
        assertThat(view.sold()).containsExactly("Rossi: ceduto a Verdi per 1,3 mln");
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonEvolutionView("Evoluzione", List.of(), "", 5, "Ritirati", List.of(),
                        "Arrivati", List.of(), "Lasciano", List.of(), null, List.of()))
                .withMessageContaining("sold title");
        assertThatNullPointerException()
                .isThrownBy(() -> new SeasonEvolutionView("Evoluzione", List.of(), "", 5, "Ritirati", List.of(),
                        "Arrivati", List.of(), "Lasciano", List.of(), "Ceduti", null))
                .withMessageContaining("sold lines");
    }

    @Test
    void aSquadPlayerBuiltWithoutTheSaleMarkHasNoneAndCanGetOne() {
        SquadPlayerView plain = new SquadPlayerView(2, "Rossi", "Portiere", 3, "", false, "", true, false);

        SquadPlayerView marked = plain.withSaleMark("V");

        assertThat(plain.saleMark()).isEmpty();
        assertThat(marked.saleMark()).isEqualTo("V");
        assertThat(marked.index()).isEqualTo(2);
        assertThat(marked.contractMark()).isEqualTo(plain.contractMark());
        assertThatNullPointerException()
                .isThrownBy(() -> plain.withSaleMark(null))
                .withMessageContaining("sale mark");
    }

    @Test
    void aRoundAvailabilityBuiltWithoutSalesHasNoSaleLinesAndCopiesTheOnesGiven() {
        RoundAvailabilityView plain = new RoundAvailabilityView("Dopo la partita", List.of());
        List<String> lines = new ArrayList<>(List.of("Rossi: ceduto a Verdi per 1,3 mln"));

        RoundAvailabilityView withSales = new RoundAvailabilityView("Dopo la partita", List.of(), lines);
        lines.clear();

        assertThat(plain.saleLines()).isEmpty();
        assertThat(withSales.saleLines()).containsExactly("Rossi: ceduto a Verdi per 1,3 mln");
        assertThatNullPointerException()
                .isThrownBy(() -> new RoundAvailabilityView("Dopo la partita", List.of(), null))
                .withMessageContaining("sale lines");
    }

    @Test
    void aPlayerDetailBuiltWithoutTheMarketPartsHasEmptyOnesAndRefusesMissingOnes() {
        PlayerSkillView skill = new PlayerSkillView("Parata", 70, 100);
        PlayerDetailView plain = new PlayerDetailView("Rossi", "portiere", 3, 5, "Chiave", List.of(skill),
                "Altre", List.of());

        assertThat(plain.transfer()).isEqualTo(TransferSectionView.none());
        assertThat(plain.sale()).isEqualTo(SaleSectionView.none());
        assertThatNullPointerException()
                .isThrownBy(() -> new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave",
                        List.of(skill), "Altre", List.of(), "", "", "", "", PastRatingsView.none(),
                        ContractView.none(), NegotiationView.none(), null, SaleSectionView.none()))
                .withMessageContaining("transfer");
        assertThatNullPointerException()
                .isThrownBy(() -> new PlayerDetailView("Rossi", "portiere", "Età: 30 anni", 3, 5, "Chiave",
                        List.of(skill), "Altre", List.of(), "", "", "", "", PastRatingsView.none(),
                        ContractView.none(), NegotiationView.none(), TransferSectionView.none(), null))
                .withMessageContaining("sale");
    }

    @Test
    void aRenewalResponseRefusesMissingParts() {
        PlayerSkillView skill = new PlayerSkillView("Parate", 70, 100);
        PlayerDetailView player = new PlayerDetailView("Rossi", "portiere", 3, 5, "Chiave", List.of(skill), "Altre",
                List.of());

        assertThatNullPointerException().isThrownBy(() -> new RenewalResponseView(null, player));
        assertThatNullPointerException().isThrownBy(() -> new RenewalResponseView("Rinnovo firmato", null));
    }

    private static CupTurnView cupTurn(String name) {
        return new CupTurnView(name, List.of(), "", List.of(), false);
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
        return new SquadPlayerView(0, name, "Portiere", stars, "", false, "", true, false);
    }

    private static SquadPlayerView playerAt(int index, String name) {
        return new SquadPlayerView(index, name, "Portiere", 3, "", false, "", true, false);
    }

    private static SquadView squad(List<SquadPlayerView> players, int maxStars) {
        SquadGroupView group = new SquadGroupView("Portieri", players);
        return new SquadView("Rossi", "Allenatore: Gialli", "Salvezza", maxStars, List.of(group));
    }
}
