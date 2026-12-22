package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingStatus;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

class CoachPresenterTest {

    private static final long LEAGUE_SEED = 11L;
    private static final String USER = "Rossi";
    private static final String MORALE_LINE = "Morale nella norma.";
    private static final String REST_IDLE =
            "La squadra salta gli allenamenti: fa bene alla testa, un po' meno alle gambe.";
    private static final String EXTRA_IDLE =
            "La squadra si allena di più e arriva più preparata, ma ai giocatori non piace.";

    private final LeaguePresenter presenter = LeaguePresenter.italian();

    @Test
    void theViewHasTheTitleAndOneRowPerDepartmentInTheOrderOfTheSquadScreen() {
        Season season = Season.started(leagueWithTheUserGoalkeeperAt(10));

        CoachView view = presenter.coach(season);

        assertThat(view.title()).isEqualTo("L'allenatore");
        List<String> titles = view.departments().stream()
                .map(CoachDepartmentView::title)
                .toList();
        assertThat(titles).containsExactly("Portieri", "Difensori", "Centrocampisti", "Attaccanti");
    }

    @Test
    void eachRowCarriesTheGradeOfTheDepartmentOutOfTen() {
        Season season = Season.started(leagueWithTheUserGoalkeeperAt(10));

        CoachView view = presenter.coach(season);

        CoachDepartmentView goalkeepers = view.departments().get(0);
        CoachDepartmentView defenders = view.departments().get(1);
        assertThat(goalkeepers.grade()).isEqualTo(1);
        assertThat(goalkeepers.maxGrade()).isEqualTo(10);
        assertThat(defenders.grade()).isEqualTo(5);
        assertThat(defenders.maxGrade()).isEqualTo(10);
    }

    @Test
    void theUserTeamWithTheBestGoalkeepersOfTheDivisionGetsTheHighestGrade() {
        Season season = Season.started(leagueWithTheUserGoalkeeperAt(100));

        CoachView view = presenter.coach(season);

        assertThat(view.departments().get(0).grade()).isEqualTo(10);
    }

    @Test
    void aSeasonWithoutUserTeamIsRejected() {
        List<LeagueGroup> groups = leagueWithTheUserGoalkeeperAt(10).groups();
        League withoutUser = new League(LEAGUE_SEED, groups, null);
        Season noUser = Season.started(withoutUser);

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.coach(noUser));
    }

    @Test
    void aNullSeasonIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> presenter.coach(null));
    }

    @Test
    void theViewsRejectGradesOutsideTheScaleAndMissingParts() {
        assertThatIllegalArgumentException().isThrownBy(() -> new CoachDepartmentView("Portieri", 0, 10));
        assertThatIllegalArgumentException().isThrownBy(() -> new CoachDepartmentView("Portieri", 11, 10));
        assertThatIllegalArgumentException().isThrownBy(() -> new CoachDepartmentView("Portieri", 1, 0));
        assertThatNullPointerException().isThrownBy(() -> new CoachDepartmentView(null, 1, 10));
        CoachCalendarView calendar = new CoachCalendarView("campionato", "coppa");
        assertThatNullPointerException()
                .isThrownBy(() -> new CoachView(null, List.of(), MORALE_LINE, calendar, List.of()));
        assertThatNullPointerException()
                .isThrownBy(() -> new CoachView("L'allenatore", null, MORALE_LINE, calendar, List.of()));
        assertThatNullPointerException()
                .isThrownBy(() -> new CoachView("L'allenatore", List.of(), null, calendar, List.of()));
        assertThatNullPointerException()
                .isThrownBy(() -> new CoachView("L'allenatore", List.of(), MORALE_LINE, null, List.of()));
        assertThatNullPointerException()
                .isThrownBy(() -> new CoachView("L'allenatore", List.of(), MORALE_LINE, calendar, null));
    }

    @Test
    void theCalendarCountsTheMatchesToTheEndOfTheLeagueAndToTheNextCupTurn() {
        CupSchedule schedule = CupSchedule.spreadOver(4, 6);
        League league = leagueWithTheUserGoalkeeperAt(10);
        Season season = new Season(league, List.of(), Absences.none(), Cup.scheduled(schedule));

        CoachCalendarView calendar = presenter.coach(season).calendar();

        assertThat(calendar.leagueLine()).isEqualTo("Alla fine del campionato mancano 6 partite");
        assertThat(calendar.cupLine()).isEqualTo("Prossimo turno di coppa (o riposo): fra 2 partite");
    }

    @Test
    void aCupTurnWaitingToBePlayedIsDueNow() {
        League league = leagueWithTheUserGoalkeeperAt(10);
        Season season = CupSeasons.firstTurnWaiting(league, Absences.none());

        CoachCalendarView calendar = presenter.coach(season).calendar();

        assertThat(calendar.cupLine()).isEqualTo("Turno di coppa (o riposo) subito");
    }

    @Test
    void anEliminatedUserHasNoCupMatchLeft() {
        League league = leagueWithTheUserGoalkeeperAt(10);
        Season season = CupSeasons.finalWaitingWithTheUserEliminated(league, USER);

        CoachCalendarView calendar = presenter.coach(season).calendar();

        assertThat(calendar.cupLine()).isEqualTo("Nessuna partita di coppa in programma");
        assertThat(calendar.leagueLine()).isEqualTo("Alla fine del campionato manca 1 partita");
    }

    @Test
    void aFinishedSeasonWithoutCupHasNothingLeftToPlay() {
        League league = leagueWithTheUserGoalkeeperAt(10);
        Season season = CupSeasons.finishedWithoutCup(league);

        CoachCalendarView calendar = presenter.coach(season).calendar();

        assertThat(calendar.leagueLine()).isEqualTo("Campionato concluso");
        assertThat(calendar.cupLine()).isEqualTo("Nessuna partita di coppa in programma");
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', quoteCharacter = '"', value = {
            "NONE;0;false;" + REST_IDLE + ";" + EXTRA_IDLE + ";true",
            "REST;4;false;Riposo attivo per la prossima partita.;Disponibile fra 4 partite;false",
            "EXTRA_TRAINING;4;false;Disponibile fra 4 partite;Allenamento extra attivo per la prossima partita.;false",
            "NONE;3;false;Disponibile fra 3 partite;Disponibile fra 3 partite;false",
            "NONE;1;false;Disponibile fra 1 partita;Disponibile fra 1 partita;false",
            "NONE;2;true;" + REST_IDLE + ";" + EXTRA_IDLE + ";false"})
    void theTrainingButtonsCarryTheirNoteAndAreEnabledOnlyWhenTheChoiceIsAvailable(String pending, int matches,
            boolean seasonOver, String restNote, String extraNote, boolean enabled) {
        Season season = seasonWithTraining(pending, matches, seasonOver);

        CoachView view = presenter.coach(season);

        List<TrainingButtonView> buttons = view.trainingButtons();
        assertThat(buttons).extracting(TrainingButtonView::choice)
                .containsExactly(TrainingChoice.REST, TrainingChoice.EXTRA_TRAINING);
        assertThat(buttons).extracting(TrainingButtonView::label).containsExactly("Riposo", "Allenamento Extra");
        assertThat(buttons).extracting(TrainingButtonView::note).containsExactly(restNote, extraNote);
        assertThat(buttons).extracting(TrainingButtonView::enabled).containsOnly(enabled);
    }

    @Test
    void theTrainingTextsSayThatTheChoiceCannotBeUndoneWithoutQuotingPercentages() {
        Season season = Season.started(leagueWithTheUserGoalkeeperAt(10));

        List<TrainingButtonView> buttons = presenter.coach(season).trainingButtons();

        for (TrainingButtonView button : buttons) {
            assertThat(button.confirmation()).contains("non si annulla");
            assertThat(button.label() + button.note() + button.confirmation()).doesNotContain("%");
        }
    }

    @ParameterizedTest
    @CsvSource({"540,590,true", "599,600,false"})
    void theMoralePhraseDependsOnlyOnTheBandOfTheMorale(int firstTenths, int secondTenths, boolean sameBand) {
        Season first = seasonWithMorale(firstTenths);
        Season second = seasonWithMorale(secondTenths);

        String firstLine = presenter.coach(first).moraleLine();
        String secondLine = presenter.coach(second).moraleLine();

        assertThat(firstLine.equals(secondLine)).isEqualTo(sameBand);
    }

    @Test
    void theMoralePhraseDoesNotChangeWithTheTrainingStatus() {
        Season free = seasonWithMorale(540);
        Season resting = seasonWithMorale(540);
        resting.recordTraining(TrainingStatus.free().choosing(TrainingChoice.REST, TrainingProfile.defaults()));

        assertThat(presenter.coach(resting).moraleLine()).isEqualTo(presenter.coach(free).moraleLine());
    }

    @ParameterizedTest
    @CsvSource({"0,Morale a terra.", "500,Morale nella norma.", "1000,Morale alle stelle."})
    void theViewCarriesThePhraseOfTheMoraleBandOfTheUserTeam(int valueTenths, String expectedPhrase) {
        Season season = Season.started(leagueWithTheUserGoalkeeperAt(10));
        TeamMorale morale = new TeamMorale(valueTenths, 0, 0);
        season.recordMorale(LeagueMorale.neutral().with(USER, morale));

        CoachView view = presenter.coach(season);

        assertThat(view.moraleLine()).isEqualTo(expectedPhrase);
    }

    private static Season seasonWithMorale(int valueTenths) {
        Season season = Season.started(leagueWithTheUserGoalkeeperAt(10));
        TeamMorale morale = new TeamMorale(valueTenths, 0, 0);
        season.recordMorale(LeagueMorale.neutral().with(USER, morale));
        return season;
    }

    private static Season seasonWithTraining(String pending, int matches, boolean seasonOver) {
        League league = leagueWithTheUserGoalkeeperAt(10);
        Season season = Season.started(league);
        if (seasonOver) {
            LeagueSimulator.standard().simulateSeason(season);
        }
        Optional<TrainingChoice> pendingChoice = pending.equals("NONE")
                ? Optional.empty()
                : Optional.of(TrainingChoice.valueOf(pending));
        season.recordTraining(new TrainingStatus(pendingChoice, matches));
        return season;
    }

    private static League leagueWithTheUserGoalkeeperAt(int userGoalkeeper) {
        LeagueTeam user = team(USER, userGoalkeeper);
        LeagueTeam second = team("Verdi", 40);
        LeagueTeam third = team("Blu", 70);
        LeagueTeam fourth = team("Gialli", 100);
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(USER, "Verdi", "Blu", "Gialli");
        LeagueGroup group = new LeagueGroup("A", 1, List.of(user, second, third, fourth), calendar);
        return new League(LEAGUE_SEED, List.of(group), USER);
    }

    private static LeagueTeam team(String name, int goalkeeperStrength) {
        Player goalkeeper = player(name + " goalkeeper", Role.GOALKEEPER, goalkeeperStrength);
        Player defender = player(name + " defender", Role.DEFENDER, 50);
        Player midfielder = player(name + " midfielder", Role.MIDFIELDER, 50);
        Player forward = player(name + " forward", Role.FORWARD, 50);
        Squad plainSquad = TestSquads.squad(name);
        Squad squad = new Squad(name, plainSquad.coach(), List.of(goalkeeper, defender, midfielder, forward));
        return new LeagueTeam(squad, TeamTier.MEDIUM);
    }

    private static Player player(String name, Role role, int strength) {
        PlayerAttributes attributes = new PlayerAttributes(strength, strength, strength, strength, strength, strength,
                strength, strength, strength);
        return new Player(name, role, Player.DEFAULT_AGE, attributes);
    }
}
