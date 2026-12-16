package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.RoleSkills;
import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestLedgers;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

class PlayerDetailRatingsAndTraitsTest {

    private static final League USER_LEAGUE = userLeague();
    private static final int GOALKEEPER_INDEX = 0;
    private static final int DEFENDER_INDEX = 1;
    private static final int MIDFIELDER_INDEX = 2;
    private static final int FORWARD_INDEX = 3;

    private final LeaguePresenter presenter = LeaguePresenter.italian();

    @Test
    void aPlayerWithoutAnyRatingHasTheNoRatingLine() {
        Season season = new Season(userLeague());

        PlayerDetailView view = presenter.playerDetail(season, DEFENDER_INDEX);

        assertThat(view.ratingLine()).isEqualTo("Nessuna pagella");
    }

    @Test
    void aPlayerWithOneMatchHasTheSingularLine() {
        RatingLedger ledger = TestLedgers.ratingsOfMatch(USER_LEAGUE, matchOf("a1 defender", Role.DEFENDER, 90, 64));

        PlayerDetailView view = presenter.playerDetail(seasonWith(ledger), DEFENDER_INDEX);

        assertThat(view.ratingLine()).isEqualTo("Pagella media 6,4 in 1 partita");
    }

    @Test
    void aPlayerWithManyMatchesHasTheAverageWeightedOnMinutes() {
        RatingLedger first = TestLedgers.ratingsOfMatch(USER_LEAGUE, matchOf("a1 defender", Role.DEFENDER, 90, 60));
        RatingLedger second = TestLedgers.withMatch(USER_LEAGUE, first, matchOf("a1 defender", Role.DEFENDER, 90, 70));
        RatingLedger ledger = TestLedgers.withMatch(USER_LEAGUE, second,
                matchOf("a1 defender", Role.DEFENDER, 90, 80));

        PlayerDetailView view = presenter.playerDetail(seasonWith(ledger), DEFENDER_INDEX);

        assertThat(view.ratingLine()).isEqualTo("Pagella media 7,0 in 3 partite");
    }

    @Test
    void theRatingLineOfAPlayerIgnoresTheRatingsOfOtherPlayers() {
        RatingLedger ledger = TestLedgers.ratingsOfMatch(USER_LEAGUE, matchOf("a1 defender", Role.DEFENDER, 90, 64));

        PlayerDetailView view = presenter.playerDetail(seasonWith(ledger), FORWARD_INDEX);

        assertThat(view.ratingLine()).isEqualTo("Nessuna pagella");
    }

    @Test
    void theRatingOfAPlayerOfAnotherTeamWithTheSameNameIsNotShown() {
        PlayerRating otherTeam = new PlayerRating("a2", "a1 defender", Role.DEFENDER, 90, 64);
        League league = leagueWhereTheSecondTeamHasAPlayerNamedLikeTheFirstTeamDefender();
        MatchRatings match = new MatchRatings(List.of(otherTeam), List.of());
        RatingLedger ledger = TestLedgers.ratingsOfMatch(league, match);
        Season season = new Season(league, List.of(), Absences.none(), Cup.none(), 1, ledger);

        PlayerDetailView view = presenter.playerDetail(season, DEFENDER_INDEX);

        assertThat(view.ratingLine()).isEqualTo("Nessuna pagella");
    }

    @Test
    void theTraitsAreShownAsLowMediumOrHighWithTheDefaultThresholds() {
        Season season = new Season(userLeagueWithTraits());

        assertThat(presenter.playerDetail(season, GOALKEEPER_INDEX).growthLine()).isEqualTo("Talento: alto");
        assertThat(presenter.playerDetail(season, GOALKEEPER_INDEX).resilienceLine()).isEqualTo("Resilienza: basso");
        assertThat(presenter.playerDetail(season, DEFENDER_INDEX).growthLine()).isEqualTo("Talento: basso");
        assertThat(presenter.playerDetail(season, DEFENDER_INDEX).resilienceLine()).isEqualTo("Resilienza: medio");
        assertThat(presenter.playerDetail(season, MIDFIELDER_INDEX).growthLine()).isEqualTo("Talento: medio");
        assertThat(presenter.playerDetail(season, MIDFIELDER_INDEX).resilienceLine())
                .isEqualTo("Resilienza: medio");
        assertThat(presenter.playerDetail(season, FORWARD_INDEX).growthLine()).isEqualTo("Talento: alto");
        assertThat(presenter.playerDetail(season, FORWARD_INDEX).resilienceLine()).isEqualTo("Resilienza: alto");
    }

    @Test
    void aPlayerWithNeutralTraitsIsShownAsMedium() {
        Season season = new Season(userLeague());

        PlayerDetailView view = presenter.playerDetail(season, GOALKEEPER_INDEX);

        assertThat(view.growthLine()).isEqualTo("Talento: medio");
        assertThat(view.resilienceLine()).isEqualTo("Resilienza: medio");
    }

    @Test
    void thePreviewOfATeamShowsTheTraitsButNoRatingLine() {
        League league = leagueWithTraits();

        PlayerDetailView view = presenter.playerDetailOf(league, "a1", GOALKEEPER_INDEX);

        assertThat(view.growthLine()).isEqualTo("Talento: alto");
        assertThat(view.resilienceLine()).isEqualTo("Resilienza: basso");
        assertThat(view.ratingLine()).isEmpty();
    }

    @Test
    void thePresenterWithOtherThresholdsClassifiesWithThem() {
        LeaguePresenter strict = presenterWith(new TraitLevelProfile(30, 95));

        PlayerDetailView view = strict.playerDetailOf(leagueWithTraits(), "a1", FORWARD_INDEX);

        assertThat(view.growthLine()).isEqualTo("Talento: medio");
        assertThat(view.resilienceLine()).isEqualTo("Resilienza: alto");
    }

    private static LeaguePresenter presenterWith(TraitLevelProfile traitLevels) {
        UserMessages leagueMessages = LeaguePresenter.italianMessages();
        UserMessages liveMessages = UserMessages.italian();
        RoleWording roleWording = new RoleWording(liveMessages);
        StandingsCalculator standings = new StandingsCalculator();
        RoleSkills skills = new RoleSkills();
        StarScale leagueScale = StarScaleDeriver.standard().derive(LeagueProfile.defaults());
        StarRater stars = new StarRater(skills, leagueScale);
        LineupPresenter lineup = LineupPresenter.standard(leagueMessages, liveMessages, roleWording, stars,
                leagueScale);
        SeasonProgressPresenter progress = SeasonProgressPresenter.standard(leagueMessages);
        return new LeaguePresenter(leagueMessages, roleWording, standings, stars, skills, lineup, progress,
                traitLevels);
    }

    private Season seasonWith(RatingLedger ledger) {
        return new Season(USER_LEAGUE, List.of(), Absences.none(), Cup.none(), 1, ledger);
    }

    private static MatchRatings matchOf(String playerName, Role role, int minutes, int tenths) {
        PlayerRating rating = new PlayerRating("a1", playerName, role, minutes, tenths);
        return new MatchRatings(List.of(rating), List.of());
    }

    private static League userLeague() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        League league = new League(7L, List.of(group), null);
        return league.withUserTeam("a1");
    }

    private static League leagueWhereTheSecondTeamHasAPlayerNamedLikeTheFirstTeamDefender() {
        Squad plain = TestSquads.squad("a2");
        Player original = plain.players().get(DEFENDER_INDEX);
        Player namesake = new Player("a1 defender", original.role(), original.age(), original.attributes());
        List<Player> players = new ArrayList<>(plain.players());
        players.set(DEFENDER_INDEX, namesake);
        Squad secondSquad = new Squad("a2", plain.coach(), players);
        LeagueTeam first = TestSquads.team("a1", TeamTier.MEDIUM);
        LeagueTeam second = new LeagueTeam(secondSquad, TeamTier.MEDIUM);
        LeagueTeam third = TestSquads.team("a3", TeamTier.MEDIUM);
        LeagueTeam fourth = TestSquads.team("a4", TeamTier.MEDIUM);
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour("a1", "a2", "a3", "a4");
        LeagueGroup group = new LeagueGroup("A", 1, List.of(first, second, third, fourth), calendar);
        League league = new League(7L, List.of(group), null);
        return league.withUserTeam("a1");
    }

    private static League userLeagueWithTraits() {
        League league = leagueWithTraits();
        return league.withUserTeam("a1");
    }

    private static League leagueWithTraits() {
        LeagueTeam traitsTeam = new LeagueTeam(squadWithTraits("a1"), TeamTier.MEDIUM);
        LeagueTeam second = TestSquads.team("a2", TeamTier.MEDIUM);
        LeagueTeam third = TestSquads.team("a3", TeamTier.MEDIUM);
        LeagueTeam fourth = TestSquads.team("a4", TeamTier.MEDIUM);
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour("a1", "a2", "a3", "a4");
        LeagueGroup group = new LeagueGroup("A", 1, List.of(traitsTeam, second, third, fourth), calendar);
        return new League(7L, List.of(group), null);
    }

    private static Squad squadWithTraits(String name) {
        Squad plain = TestSquads.squad(name);
        List<Player> players = plain.players();
        Player goalkeeper = players.get(GOALKEEPER_INDEX).withTraits(new DevelopmentTraits(80, 20));
        Player defender = players.get(DEFENDER_INDEX).withTraits(new DevelopmentTraits(39, 40));
        Player midfielder = players.get(MIDFIELDER_INDEX).withTraits(new DevelopmentTraits(40, 59));
        Player forward = players.get(FORWARD_INDEX).withTraits(new DevelopmentTraits(60, 100));
        return new Squad(name, plain.coach(), List.of(goalkeeper, defender, midfielder, forward));
    }
}
