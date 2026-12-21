package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad;
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk;
import org.tasktelemetry.matchsimulator.league.lineup.LineupNotice;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch;
import org.tasktelemetry.matchsimulator.league.simulation.UserMatchPlanner;

class LineupPresenterTest {

    private static final String USER_TEAM = "a1";
    private static final int ROSTER_SIZE = 18;
    private static final League LEAGUE = league();

    private final LeaguePresenter leaguePresenter = LeaguePresenter.italian();
    private final LineupPresenter presenter = leaguePresenter.lineupPresenter();
    private final CoachConfig config = CoachConfig.defaults();
    private final Squad roster = RosterSquads.fullRoster("Alpha");
    private final LineupDesk emptyDesk = LineupDesk.openEmpty(MatchSquad.of(roster), config);

    @Test
    void theEmptyDeskShowsTheFormationsAndTheLetterButtonsOfTheFourFourTwo() {
        LineupView view = presenter.view(emptyDesk);

        assertThat(view.formations()).extracting(FormationOptionView::label)
                .containsExactly("5-3-2", "4-5-1", "4-4-2", "3-5-2", "4-3-3", "4-2-4", "2-3-5", "3-4-3", "5-4-1");
        assertThat(view.formations()).extracting(FormationOptionView::selected)
                .containsExactly(false, false, true, false, false, false, false, false, false);
        assertThat(view.formations()).extracting(FormationOptionView::index).containsExactly(0, 1, 2, 3, 4, 5, 6, 7, 8);
        assertThat(view.buttons()).extracting(LineupButtonView::label)
                .containsExactly("P 0/1", "D 0/4", "C 0/4", "A 0/2", "R 0/4");
        assertThat(view.buttons()).extracting(LineupButtonView::letter).containsExactly(LineupLetter.values());
        assertThat(view.buttons()).allSatisfy(button -> assertThat(button.enabled()).isTrue());
        assertThat(view.buttons()).allSatisfy(button -> assertThat(button.selected()).isFalse());
        assertThat(view.confirmEnabled()).isFalse();
        assertThat(view.notice()).isEmpty();
    }

    @Test
    void thePlayersAreGroupedByRoleAndKeepTheRosterOrderWhenTheStarsAreTied() {
        LineupView view = presenter.view(emptyDesk);

        assertThat(view.groups()).extracting(SquadGroupView::title)
                .containsExactly("Portieri", "Difensori", "Centrocampisti", "Attaccanti");
        List<Integer> groupSizes = view.groups().stream()
                .map(group -> group.players().size())
                .toList();
        assertThat(groupSizes).containsExactly(2, 6, 6, 4);
        List<SquadPlayerView> lines = linesOf(view);
        assertThat(lines).extracting(SquadPlayerView::index)
                .containsExactlyElementsOf(IntStream.range(0, ROSTER_SIZE).boxed().toList());
        assertThat(lines).extracting(SquadPlayerView::name)
                .containsExactlyElementsOf(roster.players().stream().map(Player::name).toList());
        assertThat(lines).extracting(SquadPlayerView::letter).containsOnly("");
        assertThat(lines).extracting(SquadPlayerView::statusLabel).containsOnly("");
        assertThat(lines).extracting(SquadPlayerView::outOfPosition).containsOnly(false);
        assertThat(lines).extracting(SquadPlayerView::selectable).containsOnly(true);
        assertThat(lines).extracting(SquadPlayerView::youth).containsOnly(false);
        assertThat(view.groups().get(0).players()).extracting(SquadPlayerView::roleLabel)
                .containsOnly("portiere");
    }

    @Test
    void thePlayersOfEachRoleAreSortedByDecreasingStarsAndTheIndexesStayOnTheRoster() {
        Squad uneven = unevenSquad();
        LineupDesk desk = LineupDesk.openEmpty(MatchSquad.of(uneven), config);

        LineupView view = presenter.view(desk);

        SquadGroupView defenders = view.groups().get(1);
        assertThat(defenders.players()).extracting(SquadPlayerView::name)
                .containsExactly("strong", "tiedFirst", "tiedSecond", "weak");
        assertThat(defenders.players()).extracting(SquadPlayerView::stars).isSortedAccordingTo(
                Comparator.reverseOrder());
        assertThat(defenders.players()).extracting(SquadPlayerView::index).containsExactly(2, 3, 4, 1);
        for (SquadPlayerView line : defenders.players()) {
            assertThat(uneven.players().get(line.index()).name()).isEqualTo(line.name());
        }
    }

    @Test
    void tappingAPlayerOfTheSortedListAssignsThatPlayer() {
        Squad uneven = unevenSquad();
        LineupDesk desk = LineupDesk.openEmpty(MatchSquad.of(uneven), config);
        SquadPlayerView first = presenter.view(desk).groups().get(1).players().get(0);

        LineupDesk tapped = desk.selectLetter(LineupLetter.DEFENDER).tapPlayer(first.index());

        SquadPlayerView assigned = presenter.view(tapped).groups().get(1).players().get(0);
        assertThat(assigned.name()).isEqualTo("strong");
        assertThat(assigned.letter()).isEqualTo("D");
    }

    @Test
    void anUnavailablePlayerAndAYouthPlayerAreSortedByStarsLikeTheOthers() {
        Squad uneven = unevenSquad();
        Player weak = uneven.players().get(1);
        Player youth = playerWithLevel("youthStar", Role.DEFENDER, 90);
        Squad withYouth = RosterSquads.withPlayers(uneven, youth);
        MatchSquad matchSquad = new MatchSquad(withYouth, List.of(weak), List.of(youth));
        LineupDesk desk = LineupDesk.openEmpty(matchSquad, config);

        LineupView view = presenter.view(desk);

        List<SquadPlayerView> defenders = view.groups().get(1).players();
        assertThat(defenders).extracting(SquadPlayerView::name)
                .containsExactly("strong", "youthStar", "tiedFirst", "tiedSecond", "weak");
        assertThat(defenders.get(1).youth()).isTrue();
        assertThat(defenders.get(4).selectable()).isFalse();
        assertThat(defenders.get(4).statusLabel()).isEqualTo("indisponibile");
    }

    @Test
    void anAssignedLetterAppearsOnThePlayerAndInTheButtonCount() {
        LineupDesk desk = emptyDesk.selectLetter(LineupLetter.DEFENDER).tapPlayer(indexOf(Role.DEFENDER, 1));

        LineupView view = presenter.view(desk);

        assertThat(lineOf(view, Role.DEFENDER, 1).letter()).isEqualTo("D");
        assertThat(lineOf(view, Role.DEFENDER, 2).letter()).isEmpty();
        assertThat(view.buttons()).extracting(LineupButtonView::label)
                .containsExactly("P 0/1", "D 1/4", "C 0/4", "A 0/2", "R 0/4");
    }

    @Test
    void theSelectedLetterIsMarkedAndAFullLetterIsDisabled() {
        LineupDesk desk = emptyDesk.selectLetter(LineupLetter.GOALKEEPER).tapPlayer(indexOf(Role.GOALKEEPER, 1));

        LineupView afterAssignment = presenter.view(desk);
        LineupView selecting = presenter.view(desk.selectLetter(LineupLetter.FORWARD));

        assertThat(afterAssignment.buttons()).extracting(LineupButtonView::selected)
                .containsOnly(false);
        assertThat(afterAssignment.buttons().get(0).label()).isEqualTo("P 1/1");
        assertThat(afterAssignment.buttons().get(0).enabled()).isFalse();
        assertThat(selecting.buttons()).extracting(LineupButtonView::selected)
                .containsExactly(false, false, false, true, false);
    }

    @Test
    void theButtonOfTheSelectedLetterStaysSelectedWhilePlacesRemainAndEmptiesWithTheLast() {
        LineupDesk selecting = emptyDesk.selectLetter(LineupLetter.DEFENDER);
        LineupDesk threeAssigned = selecting;
        for (int number = 1; number <= 3; number++) {
            threeAssigned = threeAssigned.tapPlayer(indexOf(Role.DEFENDER, number));
        }
        LineupDesk fourAssigned = threeAssigned.tapPlayer(indexOf(Role.DEFENDER, 4));

        LineupView whilePlacesRemain = presenter.view(threeAssigned);
        LineupView afterTheLast = presenter.view(fourAssigned);

        LineupButtonView defenderButton = whilePlacesRemain.buttons().get(1);
        assertThat(defenderButton.label()).isEqualTo("D 3/4");
        assertThat(defenderButton.enabled()).isTrue();
        assertThat(defenderButton.selected()).isTrue();
        assertThat(afterTheLast.buttons()).extracting(LineupButtonView::selected).containsOnly(false);
        assertThat(afterTheLast.buttons().get(1).enabled()).isFalse();
    }

    @Test
    void theViewCarriesTheMaximumStarsAndEveryPlayerLineItsStars() {
        LineupView view = presenter.view(emptyDesk);

        assertThat(view.maxStars()).isEqualTo(StarRater.MAX_STARS);
        assertThat(linesOf(view)).extracting(SquadPlayerView::stars)
                .allSatisfy(stars -> assertThat(stars).isBetween(1, StarRater.MAX_STARS));
    }

    @Test
    void aLetterOfAnotherRoleIsShownWithTheOutOfPositionMarkAndTheReserveNever() {
        LineupDesk desk = emptyDesk.selectLetter(LineupLetter.GOALKEEPER).tapPlayer(indexOf(Role.DEFENDER, 1))
                .selectLetter(LineupLetter.DEFENDER).tapPlayer(indexOf(Role.GOALKEEPER, 2))
                .selectLetter(LineupLetter.RESERVE).tapPlayer(indexOf(Role.MIDFIELDER, 1));

        LineupView view = presenter.view(desk);

        assertThat(lineOf(view, Role.DEFENDER, 1).outOfPosition()).isTrue();
        assertThat(lineOf(view, Role.GOALKEEPER, 2).outOfPosition()).isTrue();
        assertThat(lineOf(view, Role.MIDFIELDER, 1).letter()).isEqualTo("R");
        assertThat(lineOf(view, Role.MIDFIELDER, 1).outOfPosition()).isFalse();
    }

    @Test
    void anUnavailablePlayerIsMarkedAndNotSelectable() {
        Player injured = RosterSquads.player(roster, Role.FORWARD, 1);
        MatchSquad matchSquad = new MatchSquad(roster, List.of(injured), List.of());
        LineupDesk desk = LineupDesk.openEmpty(matchSquad, config);

        LineupView view = presenter.view(desk);

        SquadPlayerView line = lineOf(view, Role.FORWARD, 1);
        assertThat(line.statusLabel()).isEqualTo("indisponibile");
        assertThat(line.selectable()).isFalse();
        assertThat(lineOf(view, Role.FORWARD, 2).selectable()).isTrue();
    }

    @Test
    void aYouthPlayerIsListedAfterTheRosterWithItsLabelAndSelectable() {
        Player youth = RosterSquads.outsider("Primavera 9.1", Role.DEFENDER);
        Squad squadWithYouth = RosterSquads.withPlayers(roster, youth);
        MatchSquad matchSquad = new MatchSquad(squadWithYouth, List.of(), List.of(youth));
        LineupDesk desk = LineupDesk.openEmpty(matchSquad, config);

        LineupView view = presenter.view(desk);

        SquadPlayerView line = view.groups().get(1).players().get(6);
        assertThat(line.name()).isEqualTo("Primavera 9.1");
        assertThat(line.index()).isEqualTo(ROSTER_SIZE);
        assertThat(line.youth()).isTrue();
        assertThat(line.statusLabel()).isEqualTo("Primavera");
        assertThat(line.selectable()).isTrue();
        assertThat(line.stars()).isEqualTo(leaguePresenter.starRater().starsOf(youth));
    }

    @Test
    void theNoticesAreTheItalianTextsOfTheSpecification() {
        Player injured = RosterSquads.player(roster, Role.FORWARD, 1);
        LineupDesk withInjured = LineupDesk.openEmpty(new MatchSquad(roster, List.of(injured), List.of()), config);
        LineupDesk goalkeeperAssigned = emptyDesk.selectLetter(LineupLetter.GOALKEEPER)
                .tapPlayer(indexOf(Role.GOALKEEPER, 1));
        LineupDesk full = fullDesk();

        assertThat(presenter.view(full.tapPlayer(indexOf(Role.FORWARD, 4))).notice())
                .isEqualTo("Formazione completa: tutti i posti sono già assegnati");
        assertThat(presenter.view(withInjured.tapPlayer(indexOf(Role.FORWARD, 1))).notice())
                .isEqualTo("Il giocatore non è disponibile");
        assertThat(presenter.view(goalkeeperAssigned.selectLetter(LineupLetter.GOALKEEPER)).notice())
                .isEqualTo("Tutti i posti di questa lettera sono già assegnati");
    }

    @Test
    void changingTheFormationShowsTheSurplusInTheButtonsAndRefusesTheConfirmation() {
        LineupDesk desk = emptyDesk;
        for (int number = 1; number <= 4; number++) {
            desk = desk.selectLetter(LineupLetter.DEFENDER).tapPlayer(indexOf(Role.DEFENDER, number));
            desk = desk.selectLetter(LineupLetter.MIDFIELDER).tapPlayer(indexOf(Role.MIDFIELDER, number));
        }

        LineupView view = presenter.view(desk.chooseFormation(3));

        assertThat(view.buttons()).extracting(LineupButtonView::label)
                .containsExactly("P 0/1", "D 4/3", "C 4/5", "A 0/2", "R 0/4");
        assertThat(view.buttons().get(1).enabled()).isFalse();
        assertThat(view.buttons().get(2).enabled()).isTrue();
        assertThat(view.formations()).extracting(FormationOptionView::selected)
                .containsExactly(false, false, false, true, false, false, false, false, false);
        assertThat(view.confirmEnabled()).isFalse();
    }

    @Test
    void aSurplusAfterAFormationChangeShowsAFixedNoticeAndLeavesTheTapNoticesFirst() {
        LineupDesk desk = emptyDesk.chooseFormation(4);
        desk = assign(desk, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        LineupDesk threeFiveTwo = desk.chooseFormation(3);
        LineupDesk afterTheChoice = threeFiveTwo.selectLetter(LineupLetter.DEFENDER);

        assertThat(presenter.view(desk).notice()).isEmpty();
        assertThat(presenter.view(threeFiveTwo).notice())
                .isEqualTo("Troppi difensori: 4 su 3. Tocca un giocatore con la D per toglierlo.");
        assertThat(presenter.view(afterTheChoice).notice())
                .isEqualTo("Tutti i posti di questa lettera sono già assegnati");
    }

    @Test
    void everyDepartmentInSurplusHasItsOwnSentenceInTheNotice() {
        LineupDesk desk = emptyDesk.chooseFormation(4);
        desk = assign(desk, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        desk = assign(desk, Role.FORWARD, 3, LineupLetter.FORWARD);

        LineupView view = presenter.view(desk.chooseFormation(3));

        assertThat(view.notice()).isEqualTo("Troppi difensori: 4 su 3. Tocca un giocatore con la D per toglierlo."
                + " Troppi attaccanti: 3 su 2. Tocca un giocatore con la A per toglierlo.");
    }

    @Test
    void theSurplusNoticeDisappearsWhenThePlayersInExcessAreRemoved() {
        LineupDesk desk = emptyDesk.chooseFormation(4);
        desk = assign(desk, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        LineupDesk threeFiveTwo = desk.chooseFormation(3);
        LineupDesk withoutSurplus = threeFiveTwo.tapPlayer(indexOf(Role.DEFENDER, 4));

        assertThat(presenter.view(threeFiveTwo).notice()).isNotEmpty();
        assertThat(presenter.view(withoutSurplus).notice()).isEmpty();
    }

    @Test
    void theConfirmationIsEnabledOnlyWithACompleteDraft() {
        LineupDesk desk = emptyDesk;
        desk = assign(desk, Role.GOALKEEPER, 1, LineupLetter.GOALKEEPER);
        desk = assign(desk, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        desk = assign(desk, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        assertThat(presenter.view(desk).confirmEnabled()).isFalse();
        desk = assign(desk, Role.FORWARD, 2, LineupLetter.FORWARD);
        assertThat(presenter.view(desk).confirmEnabled()).isFalse();
        LineupDesk threeReserves = assignReserves(desk, 3);
        assertThat(presenter.view(threeReserves).confirmEnabled()).isFalse();
        assertThat(presenter.view(threeReserves).buttons().get(4).label()).isEqualTo("R 3/4");
        assertThat(presenter.view(threeReserves).buttons().get(4).enabled()).isTrue();

        LineupDesk complete = assignReserves(desk, 4);

        assertThat(presenter.view(complete).confirmEnabled()).isTrue();
        assertThat(presenter.view(complete).buttons().get(4).label()).isEqualTo("R 4/4");
        assertThat(presenter.view(complete).buttons().get(4).enabled()).isFalse();
    }

    @Test
    void theViewRejectsANullDesk() {
        assertThatNullPointerException().isThrownBy(() -> presenter.view(null))
                .withMessageContaining("lineup desk");
    }

    @Test
    void theSquadOfTheNextMatchShowsCauseAndRoundsLeftInTheSingularAndInThePlural() {
        Player injured = RosterSquads.player(roster("a1"), Role.FORWARD, 1);
        Player suspended = RosterSquads.player(roster("a1"), Role.DEFENDER, 2);
        Player longInjured = RosterSquads.player(roster("a1"), Role.MIDFIELDER, 3);
        Absences absences = Absences.none()
                .with(idOf("a1", injured.name()), new Absence(AbsenceCause.INJURED, 4))
                .with(idOf("a1", suspended.name()), new Absence(AbsenceCause.SUSPENDED, 2))
                .with(idOf("a1", longInjured.name()), new Absence(AbsenceCause.INJURED, 5));
        Season season = new Season(league(), List.of(), absences);

        SquadView view = leaguePresenter.squad(season);

        assertThat(lineOfIndex(view, indexOf("a1", injured)).statusLabel()).isEqualTo("infortunato: 3 giornate");
        assertThat(lineOfIndex(view, indexOf("a1", suspended)).statusLabel()).isEqualTo("squalificato: 1 giornata");
        assertThat(lineOfIndex(view, indexOf("a1", longInjured)).statusLabel())
                .isEqualTo("infortunato: 4 giornate");
        assertThat(lineOfIndex(view, indexOf("a1", injured)).selectable()).isFalse();
        assertThat(allLines(view)).filteredOn(line -> !line.statusLabel().isEmpty()).hasSize(3);
    }

    @Test
    void theDetailOfAnUnavailablePlayerCarriesTheCauseAndTheRoundsLeftAndTheOthersHaveNoStatus() {
        Player injured = RosterSquads.player(roster("a1"), Role.FORWARD, 1);
        Player suspended = RosterSquads.player(roster("a1"), Role.DEFENDER, 2);
        Player available = RosterSquads.player(roster("a1"), Role.MIDFIELDER, 3);
        Absences absences = Absences.none()
                .with(idOf("a1", injured.name()), new Absence(AbsenceCause.INJURED, 4))
                .with(idOf("a1", suspended.name()), new Absence(AbsenceCause.SUSPENDED, 2));
        Season season = new Season(league(), List.of(), absences);

        PlayerDetailView injuredDetail = leaguePresenter.playerDetail(season, indexOf("a1", injured));
        PlayerDetailView suspendedDetail = leaguePresenter.playerDetail(season, indexOf("a1", suspended));
        PlayerDetailView availableDetail = leaguePresenter.playerDetail(season, indexOf("a1", available));

        assertThat(injuredDetail.statusLine()).isEqualTo("infortunato: 3 giornate");
        assertThat(suspendedDetail.statusLine()).isEqualTo("squalificato: 1 giornata");
        assertThat(availableDetail.statusLine()).isEmpty();
    }

    @Test
    void theSquadOfTheNextMatchShowsThePrimaveraAfterTheRosterWhenPlayersAreMissing() {
        Absences absences = Absences.none();
        for (int number = 1; number <= 6; number++) {
            Player defender = RosterSquads.player(roster("a1"), Role.DEFENDER, number);
            absences = absences.with(idOf("a1", defender.name()), new Absence(AbsenceCause.INJURED, 3));
        }
        for (int number = 1; number <= 3; number++) {
            Player midfielder = RosterSquads.player(roster("a1"), Role.MIDFIELDER, number);
            absences = absences.with(idOf("a1", midfielder.name()), new Absence(AbsenceCause.SUSPENDED, 3));
        }
        Season season = new Season(league(), List.of(), absences);

        SquadView view = leaguePresenter.squad(season);

        List<SquadPlayerView> youth = allLines(view).stream().filter(SquadPlayerView::youth).toList();
        assertThat(youth).hasSize(6);
        assertThat(youth).extracting(SquadPlayerView::statusLabel).containsOnly("Primavera");
        assertThat(youth).extracting(SquadPlayerView::index).containsExactlyInAnyOrder(
                ROSTER_SIZE, ROSTER_SIZE + 1, ROSTER_SIZE + 2, ROSTER_SIZE + 3, ROSTER_SIZE + 4, ROSTER_SIZE + 5);
        assertThat(youth).extracting(SquadPlayerView::name).allMatch(name -> name.startsWith("Primavera 1."));
        assertThat(youth).allSatisfy(line -> assertThat(line.selectable()).isTrue());
    }

    @Test
    void theSquadShowsTheRememberedLettersOfTheUser() {
        Season season = new Season(league());
        season.confirmUserLineup(completeDraft(roster("a1")), List.of());

        SquadView view = leaguePresenter.squad(season);

        assertThat(allLines(view).stream().map(SquadPlayerView::letter).filter(letter -> !letter.isEmpty()).toList())
                .containsExactlyInAnyOrder("P", "D", "D", "D", "D", "C", "C", "C", "C", "A", "A", "R", "R", "R", "R");
    }

    @Test
    void theHomeAsksToCompleteTheLineupUntilARememberedLineupIsCompleteAndPlayable() {
        Season season = new Season(league());

        LeagueHomeView incomplete = leaguePresenter.home(season);
        season.confirmUserLineup(completeDraft(roster("a1")), List.of());
        LeagueHomeView ready = leaguePresenter.home(season);

        assertThat(incomplete.lineupLine()).isEqualTo("Formazione da completare");
        assertThat(incomplete.lineupReady()).isFalse();
        assertThat(ready.lineupLine()).isEqualTo("Formazione: 4-4-2");
        assertThat(ready.lineupReady()).isTrue();
    }

    @Test
    void theHomeAsksToRedoTheLineupWhenARememberedStarterIsNowAbsent() {
        Season withAbsence = seasonWithAbsentPlayer(Role.DEFENDER, 1);

        LeagueHomeView view = leaguePresenter.home(withAbsence);

        assertThat(view.lineupLine()).isEqualTo("Correggi la formazione");
        assertThat(view.lineupReady()).isFalse();
    }

    @Test
    void theHomeAsksToRedoTheLineupWhenARememberedReserveIsNowAbsent() {
        Season withAbsence = seasonWithAbsentPlayer(Role.DEFENDER, 5);

        LeagueHomeView view = leaguePresenter.home(withAbsence);

        assertThat(view.lineupLine()).isEqualTo("Correggi la formazione");
        assertThat(view.lineupReady()).isFalse();
    }

    @Test
    void aRememberedLineupWithFewerReservesThanRequiredOpensIntactWithTheFreePlacesAndAsksToBeCorrected() {
        LineupDraft oneReserveShort = completeDraft(roster(USER_TEAM))
                .withoutLetter(RosterSquads.player(roster(USER_TEAM), Role.DEFENDER, 5));
        Season season = new Season(league(), List.of(), Absences.none(), oneReserveShort);

        LineupDesk desk = presenter.open(season);
        LineupView view = presenter.view(desk);

        assertThat(desk.draft()).isEqualTo(oneReserveShort);
        assertThat(view.buttons()).extracting(LineupButtonView::label)
                .containsExactly("P 1/1", "D 4/4", "C 4/4", "A 2/2", "R 3/4");
        assertThat(view.confirmEnabled()).isFalse();
        assertThat(leaguePresenter.home(season).lineupLine()).isEqualTo("Correggi la formazione");
        assertThat(leaguePresenter.home(season).lineupReady()).isFalse();
    }

    @Test
    void theHomeAndTheMatchPlannerAgreeOnWhetherTheLineupIsReady() {
        UserMatchPlanner planner = UserMatchPlanner.standard();
        Season withoutLineup = new Season(league());
        Season ready = new Season(league(), List.of(), Absences.none(), completeDraft(roster("a1")));
        Season starterAbsent = seasonWithAbsentPlayer(Role.DEFENDER, 1);
        Season reserveAbsent = seasonWithAbsentPlayer(Role.DEFENDER, 5);

        for (Season season : List.of(withoutLineup, ready, starterAbsent, reserveAbsent)) {
            assertThat(leaguePresenter.home(season).lineupReady()).isEqualTo(planner.userLineupReady(season));
        }
        assertThat(planner.userLineupReady(ready)).isTrue();
        assertThat(planner.userLineupReady(reserveAbsent)).isFalse();
        assertThat(planner.userLineupReady(starterAbsent)).isFalse();
        assertThat(planner.userLineupReady(withoutLineup)).isFalse();
    }

    @Test
    void theDeskOfTheNextMatchOpensEmptyOrOnTheRememberedLineup() {
        Season season = new Season(league());

        LineupDesk empty = presenter.open(season);
        season.confirmUserLineup(completeDraft(roster("a1")), List.of());
        LineupDesk remembered = presenter.open(season);

        assertThat(empty.draft().letters()).isEmpty();
        assertThat(empty.draft().formation().label()).isEqualTo("4-4-2");
        assertThat(remembered.completeDraft()).isPresent();
    }

    @Test
    void anInjuredStarterFreesOnlyHisLetterAndTheRestOfTheRememberedLineupOpensIntact() {
        LineupDraft remembered = completeDraft(roster(USER_TEAM));
        Player injured = RosterSquads.player(roster(USER_TEAM), Role.DEFENDER, 1);
        Season season = seasonWithAbsentPlayers(injured);

        LineupDesk desk = presenter.open(season);
        LineupView view = presenter.view(desk);

        assertThat(desk.draft().formation()).isEqualTo(remembered.formation());
        assertThat(desk.draft().letters()).isEqualTo(remembered.without(List.of(injured)).letters());
        assertThat(view.buttons()).extracting(LineupButtonView::label)
                .containsExactly("P 1/1", "D 3/4", "C 4/4", "A 2/2", "R 4/4");
        assertThat(view.buttons().get(1).enabled()).isTrue();
        SquadPlayerView injuredLine = lineOfUserPlayer(view, injured);
        assertThat(injuredLine.letter()).isEmpty();
        assertThat(injuredLine.statusLabel()).isNotEmpty();
        assertThat(injuredLine.selectable()).isFalse();
    }

    @Test
    void theInjuredStarterCannotReceiveALetterAndNoOtherPlayerReceivesOneByItself() {
        LineupDraft remembered = completeDraft(roster(USER_TEAM));
        Player injured = RosterSquads.player(roster(USER_TEAM), Role.DEFENDER, 1);
        LineupDesk desk = presenter.open(seasonWithAbsentPlayers(injured));

        LineupDesk tapped = desk.selectLetter(LineupLetter.DEFENDER).tapPlayer(indexOf(USER_TEAM, injured));

        assertThat(tapped.notice()).isEqualTo(LineupNotice.PLAYER_UNAVAILABLE);
        assertThat(tapped.draft()).isEqualTo(desk.draft());
        assertThat(tapped.draft().letters().keySet()).isSubsetOf(remembered.letters().keySet());
        assertThat(tapped.draft().letterOf(injured)).isEmpty();
    }

    @Test
    void theLineupStaysIncompleteUntilTheUserGivesTheFreedLetterAndThenItCanBeConfirmed() {
        Player injured = RosterSquads.player(roster(USER_TEAM), Role.DEFENDER, 1);
        Player replacement = RosterSquads.player(roster(USER_TEAM), Role.MIDFIELDER, 6);
        Season season = seasonWithAbsentPlayers(injured);
        UserMatchPlanner planner = UserMatchPlanner.standard();
        LineupDesk desk = presenter.open(season);
        assertThat(desk.completeDraft()).isEmpty();
        assertThat(presenter.view(desk).confirmEnabled()).isFalse();
        assertThat(planner.userLineupReady(season)).isFalse();

        LineupDesk reassigned = desk.selectLetter(LineupLetter.DEFENDER).tapPlayer(indexOf(USER_TEAM, replacement));
        LineupDraft confirmed = reassigned.completeDraft().orElseThrow();
        season.confirmUserLineup(confirmed, reassigned.matchSquad().youth());

        assertThat(presenter.view(reassigned).confirmEnabled()).isTrue();
        assertThat(season.userLineup()).contains(confirmed);
        assertThat(confirmed.letterOf(injured)).isEmpty();
        assertThat(confirmed.letterOf(replacement)).contains(LineupLetter.DEFENDER);
        assertThat(planner.userLineupReady(season)).isTrue();
        assertThat(leaguePresenter.home(season).lineupLine()).isEqualTo("Formazione: 4-4-2");
    }

    @Test
    void severalAbsentPlayersFreeOnlyTheirOwnLettersReservesIncludedAndEveryFreedPlaceMustBeFilled() {
        LineupDraft remembered = completeDraft(roster(USER_TEAM));
        Player starterDefender = RosterSquads.player(roster(USER_TEAM), Role.DEFENDER, 1);
        Player starterMidfielder = RosterSquads.player(roster(USER_TEAM), Role.MIDFIELDER, 2);
        Player reserve = RosterSquads.player(roster(USER_TEAM), Role.DEFENDER, 5);
        Player defenderReplacement = RosterSquads.player(roster(USER_TEAM), Role.FORWARD, 3);
        Player midfielderReplacement = RosterSquads.player(roster(USER_TEAM), Role.FORWARD, 4);
        Player reserveReplacement = RosterSquads.player(roster(USER_TEAM), Role.MIDFIELDER, 6);
        Season season = seasonWithAbsentPlayers(starterDefender, starterMidfielder, reserve);

        LineupDesk desk = presenter.open(season);

        List<Player> absent = List.of(starterDefender, starterMidfielder, reserve);
        assertThat(desk.draft().letters()).isEqualTo(remembered.without(absent).letters());
        assertThat(presenter.view(desk).buttons()).extracting(LineupButtonView::label)
                .containsExactly("P 1/1", "D 3/4", "C 3/4", "A 2/2", "R 3/4");
        assertThat(desk.completeDraft()).isEmpty();
        LineupDesk defenderBack = desk.selectLetter(LineupLetter.DEFENDER)
                .tapPlayer(indexOf(USER_TEAM, defenderReplacement));
        assertThat(defenderBack.completeDraft()).isEmpty();
        LineupDesk midfielderBack = defenderBack.selectLetter(LineupLetter.MIDFIELDER)
                .tapPlayer(indexOf(USER_TEAM, midfielderReplacement));
        assertThat(midfielderBack.completeDraft()).isEmpty();
        LineupDesk reassigned = midfielderBack.selectLetter(LineupLetter.RESERVE)
                .tapPlayer(indexOf(USER_TEAM, reserveReplacement));
        LineupDraft confirmed = reassigned.completeDraft().orElseThrow();
        assertThat(confirmed.letterOf(reserve)).isEmpty();
        assertThat(confirmed.letters()).hasSize(remembered.letters().size());
    }

    @Test
    void withAbsentStartersAndReservesThePrimaveraGiveFifteenSelectablePlayersAndOnlyFourReservesConfirm() {
        Absences absences = Absences.none();
        for (int number = 1; number <= 6; number++) {
            Player defender = RosterSquads.player(roster(USER_TEAM), Role.DEFENDER, number);
            absences = absences.with(idOf(USER_TEAM, defender.name()), new Absence(AbsenceCause.INJURED, 3));
        }
        for (int number = 1; number <= 3; number++) {
            Player midfielder = RosterSquads.player(roster(USER_TEAM), Role.MIDFIELDER, number);
            absences = absences.with(idOf(USER_TEAM, midfielder.name()), new Absence(AbsenceCause.SUSPENDED, 3));
        }
        Season season = new Season(league(), List.of(), absences, completeDraft(roster(USER_TEAM)));
        LineupDesk desk = presenter.open(season);
        List<Player> selectable = desk.matchSquad().squad().players().stream()
                .filter(player -> !desk.isUnavailable(player))
                .toList();
        List<Player> lettered = selectable.stream()
                .filter(player -> desk.draft().letterOf(player).isPresent())
                .toList();
        List<Player> free = selectable.stream()
                .filter(player -> !lettered.contains(player))
                .toList();

        LineupDesk oneShort = giveNextFreeLetters(desk, free.subList(0, free.size() - 1));
        LineupDesk complete = giveNextFreeLetters(oneShort, free.subList(free.size() - 1, free.size()));

        assertThat(selectable).hasSize(Team.STARTERS_COUNT + config.maximumBenchSize());
        assertThat(presenter.view(desk).confirmEnabled()).isFalse();
        assertThat(oneShort.draft().letters()).hasSize(selectable.size() - 1);
        assertThat(presenter.view(oneShort).confirmEnabled()).isFalse();
        assertThat(complete.completeDraft()).isPresent();
        assertThat(complete.draft().assignedOf(LineupLetter.RESERVE)).isEqualTo(config.maximumBenchSize());
        assertThat(presenter.view(complete).confirmEnabled()).isTrue();
    }

    @Test
    void withAWaitingCupTurnTheLineupLineAndTheReadinessFollowTheCupMatchOfTheUser() {
        Season season = CupSeasons.firstTurnWaiting(league(), Absences.none());
        UserMatchPlanner planner = UserMatchPlanner.standard();

        LeagueHomeView incomplete = leaguePresenter.home(season);
        season.confirmUserLineup(completeDraft(roster(USER_TEAM)), List.of());
        LeagueHomeView ready = leaguePresenter.home(season);

        assertThat(incomplete.lineupLine()).isEqualTo("Formazione da completare");
        assertThat(incomplete.lineupReady()).isFalse();
        assertThat(ready.lineupLine()).isEqualTo("Formazione: 4-4-2");
        assertThat(ready.lineupReady()).isTrue();
        assertThat(presenter.isLineupReady(season)).isTrue();
        assertThat(planner.userLineupReady(season)).isTrue();
        assertThat(planner.nextUserMatch(season).orElseThrow().competition()).isEqualTo(MatchCompetition.CUP);
    }

    @Test
    void aPrimaveraPlayerConfirmedInTheCupLineupStaysAndTheLineupIsReadyForTheCupMatchWithTheSameYouth() {
        Season season = CupSeasons.firstTurnWaiting(league(), nineAbsentStarters());
        season.confirmUserLineup(completeDraft(roster(USER_TEAM)), List.of());
        LineupDesk desk = presenter.open(season);
        List<Player> youth = desk.matchSquad().youth();

        LineupDesk complete = giveNextFreeLetters(desk, freePlayersOf(desk));
        LineupDraft confirmed = complete.completeDraft().orElseThrow();
        season.confirmUserLineup(confirmed, youth);
        UserMatch match = UserMatchPlanner.standard().nextUserMatch(season).orElseThrow();

        assertThat(youth).isNotEmpty();
        assertThat(youth).anySatisfy(player -> assertThat(confirmed.letterOf(player)).isPresent());
        assertThat(season.userLineup()).contains(confirmed);
        assertThat(presenter.isLineupReady(season)).isTrue();
        assertThat(leaguePresenter.home(season).lineupLine()).isEqualTo("Formazione: 4-4-2");
        assertThat(match.competition()).isEqualTo(MatchCompetition.CUP);
        assertThat(match.youth()).isEqualTo(youth);
        assertThat(match.userSelection().humanLineup().orElseThrow().letters()).isEqualTo(confirmed.letters());
    }

    private static Absences nineAbsentStarters() {
        Absences absences = Absences.none();
        for (int number = 1; number <= 6; number++) {
            Player defender = RosterSquads.player(roster(USER_TEAM), Role.DEFENDER, number);
            absences = absences.with(idOf(USER_TEAM, defender.name()), new Absence(AbsenceCause.INJURED, 99));
        }
        for (int number = 1; number <= 3; number++) {
            Player midfielder = RosterSquads.player(roster(USER_TEAM), Role.MIDFIELDER, number);
            absences = absences.with(idOf(USER_TEAM, midfielder.name()), new Absence(AbsenceCause.SUSPENDED, 99));
        }
        return absences;
    }

    private static List<Player> freePlayersOf(LineupDesk desk) {
        return desk.matchSquad().squad().players().stream()
                .filter(player -> !desk.isUnavailable(player))
                .filter(player -> desk.draft().letterOf(player).isEmpty())
                .toList();
    }

    private LineupDesk giveNextFreeLetters(LineupDesk desk, List<Player> players) {
        LineupDesk updated = desk;
        for (Player player : players) {
            LineupLetter letter = firstLetterWithAFreePlace(updated.draft());
            int index = updated.matchSquad().squad().players().indexOf(player);
            updated = updated.selectLetter(letter).tapPlayer(index);
        }
        return updated;
    }

    private LineupLetter firstLetterWithAFreePlace(LineupDraft draft) {
        return Arrays.stream(LineupLetter.values())
                .filter(draft::canAssign)
                .findFirst()
                .orElseThrow();
    }

    private SquadPlayerView lineOfUserPlayer(LineupView view, Player player) {
        int index = indexOf(USER_TEAM, player);
        return linesOf(view).stream()
                .filter(line -> line.index() == index)
                .findFirst()
                .orElseThrow();
    }

    private static Season seasonWithAbsentPlayers(Player... absent) {
        LineupDraft draft = completeDraft(roster(USER_TEAM));
        Absences absences = Absences.none();
        for (Player player : absent) {
            absences = absences.with(idOf(USER_TEAM, player.name()), new Absence(AbsenceCause.INJURED, 3));
        }
        return new Season(league(), List.of(), absences, draft);
    }

    private LineupDesk fullDesk() {
        LineupDesk desk = assign(emptyDesk, Role.GOALKEEPER, 1, LineupLetter.GOALKEEPER);
        desk = assign(desk, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        desk = assign(desk, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        desk = assign(desk, Role.FORWARD, 2, LineupLetter.FORWARD);
        return assignReserves(desk, config.maximumBenchSize());
    }

    private LineupDesk assign(LineupDesk desk, Role role, int count, LineupLetter letter) {
        LineupDesk updated = desk;
        for (int number = 1; number <= count; number++) {
            updated = updated.selectLetter(letter).tapPlayer(indexOf(role, number));
        }
        return updated;
    }

    private LineupDesk assignReserves(LineupDesk desk, int count) {
        LineupDesk updated = desk;
        int assigned = 0;
        for (int index = 0; index < roster.players().size() && assigned < count; index++) {
            Player player = updated.playerAt(index);
            if (updated.draft().letterOf(player).isEmpty()) {
                updated = updated.selectLetter(LineupLetter.RESERVE).tapPlayer(index);
                assigned++;
            }
        }
        return updated;
    }

    private int indexOf(Role role, int number) {
        Player player = RosterSquads.player(roster, role, number);
        return roster.players().indexOf(player);
    }

    private int indexOf(String teamName, Player player) {
        return roster(teamName).players().indexOf(player);
    }

    private static Season seasonWithAbsentPlayer(Role role, int number) {
        LineupDraft draft = completeDraft(roster(USER_TEAM));
        Player absent = RosterSquads.player(roster(USER_TEAM), role, number);
        Absences absences = Absences.none().with(idOf(USER_TEAM, absent.name()), new Absence(AbsenceCause.INJURED, 3));
        return new Season(league(), List.of(), absences, draft);
    }

    private static Squad roster(String teamName) {
        return RosterSquads.fullRoster(teamName);
    }

    private static PlayerId idOf(String teamName, String playerName) {
        return LEAGUE.idOf(teamName, playerName);
    }

    private static League league() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, USER_TEAM, "a2", "a3", "a4");
        return new League(7L, List.of(group), USER_TEAM);
    }

    private Squad unevenSquad() {
        Player keeper = playerWithLevel("keeper", Role.GOALKEEPER, 50);
        Player weak = playerWithLevel("weak", Role.DEFENDER, 20);
        Player strong = playerWithLevel("strong", Role.DEFENDER, 90);
        Player tiedFirst = playerWithLevel("tiedFirst", Role.DEFENDER, 60);
        Player tiedSecond = playerWithLevel("tiedSecond", Role.DEFENDER, 60);
        return new Squad("Uneven", roster.coach(), List.of(keeper, weak, strong, tiedFirst, tiedSecond));
    }

    private static Player playerWithLevel(String name, Role role, int level) {
        PlayerAttributes attributes = new PlayerAttributes(level, level, level, level, level, level, level, level,
                level);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }

    private static List<SquadPlayerView> linesOf(LineupView view) {
        return view.groups().stream()
                .flatMap(group -> group.players().stream())
                .toList();
    }

    private static List<SquadPlayerView> allLines(SquadView view) {
        return view.groups().stream()
                .flatMap(group -> group.players().stream())
                .toList();
    }

    private SquadPlayerView lineOf(LineupView view, Role role, int number) {
        int index = indexOf(role, number);
        return linesOf(view).stream()
                .filter(line -> line.index() == index)
                .findFirst()
                .orElseThrow();
    }

    private static SquadPlayerView lineOfIndex(SquadView view, int index) {
        return allLines(view).stream()
                .filter(line -> line.index() == index)
                .findFirst()
                .orElseThrow();
    }

    private static LineupDraft completeDraft(Squad squad) {
        Formation fourFourTwo = new Formation(4, 4, 2, 0);
        LineupDraft draft = LineupDraft.empty(fourFourTwo, CoachConfig.defaults().maximumBenchSize())
                .withLetter(RosterSquads.player(squad, Role.GOALKEEPER, 1), LineupLetter.GOALKEEPER);
        draft = withLetters(draft, squad, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        draft = withLetters(draft, squad, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        draft = withLetters(draft, squad, Role.FORWARD, 2, LineupLetter.FORWARD);
        return RosterSquads.withReserves(draft, squad, CoachConfig.defaults().maximumBenchSize());
    }

    private static LineupDraft withLetters(LineupDraft draft, Squad squad, Role role, int count, LineupLetter letter) {
        LineupDraft updated = draft;
        for (int number = 1; number <= count; number++) {
            updated = updated.withLetter(RosterSquads.player(squad, role, number), letter);
        }
        return updated;
    }
}
