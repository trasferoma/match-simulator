package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceRecorder;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.AvailabilityProfile;
import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.summary.MatchIncident;

class AvailabilitySimulationTest {

    private static final long LEAGUE_SEED = 2026L;
    private static final int UNTIL_THE_END = 99;
    private static final int ROUNDS_COMPARED = 12;

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final FixtureSidesAssembler sidesAssembler = FixtureSidesAssembler.standard();
    private final MatchPreparation preparation = MatchPreparation.standard();
    private final MatchSeedDeriver seedDeriver = new MatchSeedDeriver();

    @Test
    void withAnEmptyRegisterPlayFixtureGivesTheResultOfSimulateFixtureForEveryMatchOfTheRound() {
        League league = leagueOfSix();
        Season season = new Season(league);

        for (int round = 1; round <= 3; round++) {
            for (Fixture fixture : fixturesOfRound(league, round)) {
                MatchResult simulated = simulator.simulateFixture(league, round, fixture);
                SimulatedFixture played = simulator.playFixture(season, round, fixture);
                assertThat(played.result()).isEqualTo(simulated);
            }
        }
    }

    @Test
    void theResultsOfARoundDependOnTheRegisterAtTheStartOfTheRound() {
        League league = leagueOfSix();
        Fixture hitFixture = fixturesOfRound(league, 1).get(0);
        Fixture untouchedFixture = fixtureWithout(league, hitFixture);
        LeagueTeam hitRoster = league.teamNamed(hitFixture.home());
        Absences heavyAbsences = absentUntilTheEnd(Absences.none(), hitRoster, 1, 5, 5, 3);
        Season withoutAbsences = new Season(league);
        Season withAbsences = new Season(league, List.of(), heavyAbsences);

        List<MatchResult> hitBefore = resultsOverRounds(withoutAbsences, hitFixture);
        List<MatchResult> hitAfter = resultsOverRounds(withAbsences, hitFixture);
        List<MatchResult> untouchedBefore = resultsOverRounds(withoutAbsences, untouchedFixture);
        List<MatchResult> untouchedAfter = resultsOverRounds(withAbsences, untouchedFixture);

        assertThat(hitAfter).isNotEqualTo(hitBefore);
        assertThat(untouchedAfter).isEqualTo(untouchedBefore);
    }

    @Test
    void noUnavailablePlayerIsFieldedAndThePrimaveraFillTheMissingPlaces() {
        League league = leagueOfSix();
        Fixture fixture = fixturesOfRound(league, 1).get(0);
        LeagueTeam roster = league.teamNamed(fixture.home());
        Absences absences = absentUntilTheEnd(Absences.none(), roster, 1, 5, 4, 2);
        Season season = new Season(league, List.of(), absences);

        FixtureSides sides = assembleSides(season, 1, fixture);
        PreparedMatch prepared = prepare(sides);

        List<Player> unavailable = sides.home().matchSquad().unavailable();
        List<Player> youth = sides.home().youth();
        Team fielded = prepared.home();
        assertThat(unavailable).hasSize(12);
        assertThat(youth).hasSize(6);
        List<Player> fieldedPlayers = new ArrayList<>(fielded.starters());
        fieldedPlayers.addAll(fielded.bench());
        assertThat(fielded.starters()).doesNotContainAnyElementsOf(unavailable);
        assertThat(fielded.bench()).doesNotContainAnyElementsOf(unavailable);
        assertThat(fieldedPlayers).containsAll(youth);
    }

    @Test
    void aSeasonPlayedWithManyAbsencesNeverRegistersAPrimavera() {
        League league = leagueOfSix();
        Absences absences = Absences.none();
        for (LeagueTeam team : league.groups().get(0).teams()) {
            absences = absentUntilTheEnd(absences, team, 1, 3, 3, 2);
        }
        Season season = new Season(league, List.of(), absences);
        List<PlayerId> rosterPlayerIds = rosterPlayerIdsOf(league);

        while (!season.isOver()) {
            simulator.simulateRound(season);
            assertThat(season.absences().entries())
                    .extracting(Absences.Entry::playerId)
                    .isSubsetOf(rosterPlayerIds);
        }
    }

    @Test
    void theOrderOfTheMatchesOfARoundDoesNotChangeTheirResults() {
        League league = leagueOfSix();
        LeagueTeam roster = league.teamNamed(firstTeamName(league));
        Absences absences = absentUntilTheEnd(Absences.none(), roster, 1, 3, 3, 2);
        Season season = new Season(league, List.of(), absences);
        List<Fixture> fixtures = new ArrayList<>(fixturesOfRound(league, 1));
        List<SimulatedFixture> forward = playAll(season, fixtures);
        Collections.reverse(fixtures);

        List<SimulatedFixture> backward = playAll(season, fixtures);

        Collections.reverse(backward);
        assertThat(backward).isEqualTo(forward);
    }

    @Test
    void theSameLeagueWithTheSameAbsencesGivesTheSameSeason() {
        League league = leagueOfSix();
        LeagueTeam roster = league.teamNamed(firstTeamName(league));
        Absences absences = absentUntilTheEnd(Absences.none(), roster, 1, 3, 3, 2);
        Season first = new Season(league, List.of(), absences);
        Season second = new Season(league, List.of(), absences);

        simulator.simulateSeason(first);
        LeagueSimulator.standard().simulateSeason(second);

        assertThat(second.closedResults()).isEqualTo(first.closedResults());
        assertThat(second.absences()).isEqualTo(first.absences());
    }

    @Test
    void anIncidentOfTheUserMatchEntersTheRegisterTogetherWithTheOtherOnes() {
        League leagueWithoutUser = leagueOfSix();
        String userTeamName = firstTeamName(leagueWithoutUser);
        League league = leagueWithoutUser.withUserTeam(userTeamName);
        Season season = new Season(league);
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        Player sentOff = league.teamNamed(userTeamName).squad().players().get(0);
        TeamIncident userIncident = new TeamIncident(userTeamName,
                new MatchIncident.SentOff(sideOf(userFixture, userTeamName), sentOff));
        ExternalMatchResult userResult = new ExternalMatchResult(
                userFixture.home(), userFixture.away(), 1, 0, List.of(userIncident));
        List<TeamIncident> incidentsInCalendarOrder = incidentsOfRound(season, userFixture, userIncident);
        Absences expected = new AbsenceRecorder(AvailabilityProfile.defaults())
                .record(league, Absences.none(), 1, incidentsInCalendarOrder);

        simulator.playRound(season, userResult);

        assertThat(season.absences()).isEqualTo(expected);
        assertThat(season.absences().absenceOf(league.idOf(userTeamName, sentOff.name())))
                .contains(new Absence(AbsenceCause.SUSPENDED, 4));
    }

    @Test
    void theRememberedLineupOfTheUserReachesTheSelectionOfTheUserSideOnly() {
        League leagueWithoutUser = leagueOfSix();
        String userTeamName = firstTeamName(leagueWithoutUser);
        League league = leagueWithoutUser.withUserTeam(userTeamName);
        Season season = new Season(league);
        Fixture userFixture = season.userFixtureOfNextRound().orElseThrow();
        Squad userRoster = league.teamNamed(userTeamName).squad();
        LineupDraft draft = RememberedLineups.completeFourFourTwo(userRoster);
        season.confirmUserLineup(draft, List.of());

        FixtureSides sides = assembleSides(season, 1, userFixture);

        FixtureSide userSide = userFixture.home().equals(userTeamName) ? sides.home() : sides.away();
        FixtureSide otherSide = userFixture.home().equals(userTeamName) ? sides.away() : sides.home();
        assertThat(userSide.selection().humanLineup()).contains(draft);
        assertThat(otherSide.selection().humanLineup()).isEmpty();
    }

    private FixtureSides assembleSides(Season season, int round, Fixture fixture) {
        long seed = seedDeriver.seedOf(season.league().seed(), round, fixture);
        return sidesAssembler.assemble(season, round, seed, fixture);
    }

    private PreparedMatch prepare(FixtureSides sides) {
        Squad homeSquad = sides.home().squad();
        Squad awaySquad = sides.away().squad();
        return preparation.prepare(homeSquad, awaySquad, sides.home().selection(), sides.away().selection());
    }

    private List<TeamIncident> incidentsOfRound(Season season, Fixture userFixture, TeamIncident userIncident) {
        List<TeamIncident> incidents = new ArrayList<>();
        for (Fixture fixture : fixturesOfRound(season.league(), 1)) {
            if (fixture.equals(userFixture)) {
                incidents.add(userIncident);
            } else {
                incidents.addAll(simulator.playFixture(season, 1, fixture).incidents());
            }
        }
        return incidents;
    }

    private List<SimulatedFixture> playAll(Season season, List<Fixture> fixtures) {
        List<SimulatedFixture> played = new ArrayList<>();
        for (Fixture fixture : fixtures) {
            played.add(simulator.playFixture(season, 1, fixture));
        }
        return played;
    }

    private List<MatchResult> resultsOverRounds(Season season, Fixture fixture) {
        return IntStream.rangeClosed(1, ROUNDS_COMPARED)
                .mapToObj(round -> simulator.playFixture(season, round, fixture))
                .map(SimulatedFixture::result)
                .toList();
    }

    private static Absences absentUntilTheEnd(
            Absences current, LeagueTeam team, int goalkeepers, int defenders, int midfielders, int forwards) {
        Squad roster = team.squad();
        List<Player> absent = new ArrayList<>();
        absent.addAll(firstOf(roster, Role.GOALKEEPER, goalkeepers));
        absent.addAll(firstOf(roster, Role.DEFENDER, defenders));
        absent.addAll(firstOf(roster, Role.MIDFIELDER, midfielders));
        absent.addAll(firstOf(roster, Role.FORWARD, forwards));
        Absence absence = new Absence(AbsenceCause.INJURED, UNTIL_THE_END);
        Absences updated = current;
        for (Player player : absent) {
            updated = updated.with(team.idOf(player.name()), absence);
        }
        return updated;
    }

    private static List<Player> firstOf(Squad roster, Role role, int count) {
        return roster.players().stream()
                .filter(player -> player.role() == role)
                .limit(count)
                .toList();
    }

    private static MatchSide sideOf(Fixture fixture, String teamName) {
        if (fixture.home().equals(teamName)) {
            return MatchSide.HOME;
        }
        return MatchSide.AWAY;
    }

    private static Fixture fixtureWithout(League league, Fixture hitFixture) {
        return fixturesOfRound(league, 1).stream()
                .filter(fixture -> !fixture.home().equals(hitFixture.home()))
                .filter(fixture -> !fixture.away().equals(hitFixture.home()))
                .filter(fixture -> !fixture.home().equals(hitFixture.away()))
                .filter(fixture -> !fixture.away().equals(hitFixture.away()))
                .findFirst()
                .orElseThrow();
    }

    private static List<PlayerId> rosterPlayerIdsOf(League league) {
        return league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .flatMap(team -> team.playerIds().stream())
                .toList();
    }

    private static List<Fixture> fixturesOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .toList();
    }

    private static String firstTeamName(League league) {
        return league.groups().get(0).teams().get(0).name();
    }

    private static League leagueOfSix() {
        TierBand strong = new TierBand(TeamTier.STRONG, 2, 70, 76);
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 69);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        DivisionProfile division = new DivisionProfile("A", 2, List.of(strong, medium, weak), 0);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(division), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(profile, LEAGUE_SEED);
    }
}
