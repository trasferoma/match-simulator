package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class CoachPresenterTest {

    private static final long LEAGUE_SEED = 11L;
    private static final String USER = "Rossi";
    private static final String MORALE_LINE = "Morale nella norma.";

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
        assertThatNullPointerException().isThrownBy(() -> new CoachView(null, List.of(), MORALE_LINE));
        assertThatNullPointerException().isThrownBy(() -> new CoachView("L'allenatore", null, MORALE_LINE));
        assertThatNullPointerException().isThrownBy(() -> new CoachView("L'allenatore", List.of(), null));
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
