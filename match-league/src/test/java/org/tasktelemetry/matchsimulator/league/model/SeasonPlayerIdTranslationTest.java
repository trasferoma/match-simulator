package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.tally.SeasonTally;
import org.tasktelemetry.matchsimulator.league.tally.TallyLedger;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.MatchTallies;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;
import org.tasktelemetry.matchsimulator.summary.PlayerTally;

class SeasonPlayerIdTranslationTest {

    private static final String HOMONYM = "a1 defender";
    private static final String YOUTH_PLAYER = "Primavera Esposito";
    private static final int DEFENDER_INDEX = 1;
    private static final int INJURED_UNTIL_ROUND = 4;

    @Test
    void theRatingsTalliesAndAbsencesOfARoundLandOnTheIdOfTheRosterPlayer() {
        League league = leagueWithHomonyms();
        Season season = new Season(league);
        PlayerId rated = league.idOf("a1", "a1 midfielder");
        PlayerId absent = league.idOf("a2", "a2 forward");
        MatchRatings ratings = new MatchRatings(
                List.of(new PlayerRating("a1", "a1 midfielder", Role.MIDFIELDER, 90, 60)), List.of());
        MatchTallies tallies = new MatchTallies(
                List.of(new PlayerTally("a1", "a1 midfielder", 90, 2, 0, 0)), List.of());
        Absences absences = Absences.none().with(absent, new Absence(AbsenceCause.INJURED, INJURED_UNTIL_ROUND));

        season.closeRound(firstRound(league), absences, List.of(ratings), List.of(tallies));

        assertThat(season.ratings().performanceOf(rated)).contains(new SeasonPerformance(1, 90, 5400));
        assertThat(season.tallies().tallyOf(rated)).contains(new SeasonTally(1, 90, 2, 0, 0));
        assertThat(season.absences().absenceOf(absent)).isPresent();
    }

    @Test
    void twoHomonymsOfDifferentTeamsStayDistinct() {
        League league = leagueWithHomonyms();
        Season season = new Season(league);
        PlayerId first = league.idOf("a1", HOMONYM);
        PlayerId second = league.idOf("a2", HOMONYM);
        MatchRatings ratings = new MatchRatings(
                List.of(new PlayerRating("a1", HOMONYM, Role.DEFENDER, 90, 60)),
                List.of(new PlayerRating("a2", HOMONYM, Role.DEFENDER, 90, 80)));

        season.closeRound(firstRound(league), Absences.none(), List.of(ratings));

        assertThat(first).isNotEqualTo(second);
        assertThat(season.ratings().entries()).containsOnlyKeys(first, second);
        assertThat(season.ratings().performanceOf(first).orElseThrow().averageTenths()).isEqualTo(60);
        assertThat(season.ratings().performanceOf(second).orElseThrow().averageTenths()).isEqualTo(80);
    }

    @Test
    void thePrimaveraIsLeftOutOfTheLedgers() {
        League league = leagueWithHomonyms();
        Season season = new Season(league);
        PlayerId rostered = league.idOf("a1", "a1 midfielder");
        MatchRatings ratings = new MatchRatings(
                List.of(new PlayerRating("a1", "a1 midfielder", Role.MIDFIELDER, 90, 60),
                        new PlayerRating("a1", YOUTH_PLAYER, Role.MIDFIELDER, 30, 70)),
                List.of());
        MatchTallies tallies = new MatchTallies(
                List.of(new PlayerTally("a1", "a1 midfielder", 90, 0, 0, 0),
                        new PlayerTally("a1", YOUTH_PLAYER, 30, 1, 0, 0)),
                List.of());

        season.closeRound(firstRound(league), Absences.none(), List.of(ratings), List.of(tallies));

        assertThat(season.ratings().entries()).containsOnlyKeys(rostered);
        assertThat(season.tallies().entries()).containsOnlyKeys(rostered);
    }

    @Test
    void aRegistryWithAnIdOutsideTheRostersIsRejected() {
        League league = leagueWithHomonyms();
        Season season = new Season(league);
        PlayerId outsider = PlayerId.of(league.nextPlayerId() + 1);
        RatingLedger ratings = RatingLedger.EMPTY.withPerformance(outsider, new SeasonPerformance(1, 90, 5400));
        TallyLedger tallies = TallyLedger.EMPTY.withTally(outsider, new SeasonTally(1, 90, 0, 0, 0));
        Absences absences = Absences.none().with(outsider, new Absence(AbsenceCause.INJURED, INJURED_UNTIL_ROUND));

        assertThatThrownBy(() -> season.recordTallies(tallies))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in any roster");
        assertThatThrownBy(() -> new Season(league, List.of(), Absences.none(), Cup.none(), 1, ratings))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in any roster");
        assertThatThrownBy(() -> new Season(league, List.of(), absences))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown player");
    }

    private static List<MatchResult> firstRound(League league) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(1)) {
                results.add(new MatchResult(1, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }

    private static League leagueWithHomonyms() {
        Squad plain = TestSquads.squad("a2");
        Player original = plain.players().get(DEFENDER_INDEX);
        Player homonym = new Player(HOMONYM, original.role(), original.age(), original.attributes());
        List<Player> players = new ArrayList<>(plain.players());
        players.set(DEFENDER_INDEX, homonym);
        Squad secondSquad = new Squad("a2", plain.coach(), players);
        LeagueTeam first = TestSquads.team("a1", TeamTier.MEDIUM);
        LeagueTeam second = new LeagueTeam(secondSquad, TeamTier.MEDIUM);
        LeagueTeam third = TestSquads.team("a3", TeamTier.MEDIUM);
        LeagueTeam fourth = TestSquads.team("a4", TeamTier.MEDIUM);
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour("a1", "a2", "a3", "a4");
        LeagueGroup group = new LeagueGroup("A", 1, List.of(first, second, third, fourth), calendar);
        return new League(7L, List.of(group), null);
    }
}
