package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public final class ManagementSeasons {

    public static final String ALPHA = "Alpha";
    public static final String BRAVO = "Bravo";
    public static final String CHARLIE = "Charlie";
    public static final String DELTA = "Delta";
    public static final String ECHO = "Echo";
    public static final String FOXTROT = "Foxtrot";
    public static final String GOLF = "Golf";
    public static final String HOTEL = "Hotel";

    public static final int ROUNDS_OF_THE_SEASON = 6;

    private static final long SEED = 11L;
    private static final int TEAMS_IN_THE_SINGLE_SERIES = 4;

    private ManagementSeasons() {
    }

    public static League singleSeriesLeague(String userTeam) {
        LeagueGroup group = upperGroup();
        return new League(SEED, List.of(group), userTeam);
    }

    public static League singleSeriesLeagueWithoutUser() {
        LeagueGroup group = upperGroup();
        return new League(SEED, List.of(group), null);
    }

    public static League oneSeriesOfTwoGroupsLeague(String userTeam) {
        LeagueGroup first = upperGroup();
        LeagueGroup second = lowerGroup("A", 2);
        return new League(SEED, List.of(first, second), userTeam);
    }

    public static League twoSeriesLeague(String userTeam) {
        LeagueGroup upper = upperGroup();
        LeagueGroup lower = lowerGroup("B", 1);
        return new League(SEED, List.of(upper, lower), userTeam);
    }

    public static List<String> twoSeriesTableInRatingOrder() {
        return List.of(ALPHA, BRAVO, CHARLIE, DELTA, ECHO, FOXTROT, GOLF, HOTEL);
    }

    public static Season afterRounds(League league, int closedRounds, List<String> tableBestFirst) {
        List<List<MatchResult>> rounds = closedRoundsOf(league, closedRounds, tableBestFirst);
        return new Season(league, rounds);
    }

    public static Season afterRoundsAndCupTurns(League league, int closedRounds, List<String> tableBestFirst,
            List<CupTurnResult> closedTurns) {
        List<List<MatchResult>> rounds = closedRoundsOf(league, closedRounds, tableBestFirst);
        Cup cup = cupWith(closedTurns);
        return new Season(league, rounds, Absences.none(), cup);
    }

    public static Season withApproval(Season season, ManagementApproval approval) {
        season.recordManagementApproval(approval);
        return season;
    }

    public static CupTurnResult semifinals(String winnerOfAlphaDelta, String winnerOfBravoCharlie) {
        CupTie alphaDelta = tieWon(ALPHA, DELTA, winnerOfAlphaDelta);
        CupTie bravoCharlie = tieWon(BRAVO, CHARLIE, winnerOfBravoCharlie);
        return new CupTurnResult(1, List.of(alphaDelta, bravoCharlie), List.of());
    }

    public static CupTurnResult semifinalsWithByes(String winnerOfBravoCharlie, List<String> byes) {
        CupTie bravoCharlie = tieWon(BRAVO, CHARLIE, winnerOfBravoCharlie);
        return new CupTurnResult(1, List.of(bravoCharlie), byes);
    }

    public static CupTurnResult cupFinal(String home, String away, String winner) {
        CupTie tie = tieWon(home, away, winner);
        return new CupTurnResult(2, List.of(tie), List.of());
    }

    private static Cup cupWith(List<CupTurnResult> closedTurns) {
        CupSchedule schedule = CupSchedule.spreadOver(TEAMS_IN_THE_SINGLE_SERIES, ROUNDS_OF_THE_SEASON);
        Cup cup = Cup.scheduled(schedule);
        for (CupTurnResult turn : closedTurns) {
            cup = cup.withClosedTurn(turn);
        }
        return cup;
    }

    private static CupTie tieWon(String home, String away, String winner) {
        boolean homeWins = winner.equals(home);
        int homeGoals = homeWins ? 1 : 0;
        int awayGoals = homeWins ? 0 : 1;
        return new CupTie(home, away, homeGoals, awayGoals, 0, 0, winner, CupDecision.FULL_TIME);
    }

    private static List<List<MatchResult>> closedRoundsOf(League league, int closedRounds,
            List<String> tableBestFirst) {
        return IntStream.rangeClosed(1, closedRounds)
                .mapToObj(round -> resultsOfRound(league, round, tableBestFirst))
                .toList();
    }

    private static List<MatchResult> resultsOfRound(League league, int round, List<String> tableBestFirst) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> resultWonByTheBetterRanked(round, fixture, tableBestFirst))
                .toList();
    }

    private static MatchResult resultWonByTheBetterRanked(int round, Fixture fixture, List<String> tableBestFirst) {
        int homeRank = tableBestFirst.indexOf(fixture.home());
        int awayRank = tableBestFirst.indexOf(fixture.away());
        boolean homeIsBetter = homeRank < awayRank;
        int homeGoals = homeIsBetter ? 1 : 0;
        int awayGoals = homeIsBetter ? 0 : 1;
        return new MatchResult(round, fixture.home(), fixture.away(), homeGoals, awayGoals);
    }

    private static LeagueGroup upperGroup() {
        List<LeagueTeam> teams = List.of(team(ALPHA, 70), team(BRAVO, 60), team(CHARLIE, 50), team(DELTA, 40));
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(ALPHA, BRAVO, CHARLIE, DELTA);
        return new LeagueGroup("A", 1, teams, calendar);
    }

    private static LeagueGroup lowerGroup(String division, int index) {
        List<LeagueTeam> teams = List.of(team(ECHO, 65), team(FOXTROT, 55), team(GOLF, 45), team(HOTEL, 35));
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(ECHO, FOXTROT, GOLF, HOTEL);
        return new LeagueGroup(division, index, teams, calendar);
    }

    private static LeagueTeam team(String name, int rating) {
        Squad squad = squadOfRating(name, rating);
        return new LeagueTeam(squad, TeamTier.MEDIUM);
    }

    private static Squad squadOfRating(String name, int rating) {
        PlayerAttributes attributes = new PlayerAttributes(rating, rating, rating, rating, rating, rating, rating,
                rating, rating);
        Player goalkeeper = new Player(name + " goalkeeper", Role.GOALKEEPER, Player.DEFAULT_AGE, attributes);
        CoachProfile coach = new CoachProfile(name + " coach", new CoachAttributes(50));
        return new Squad(name, coach, List.of(goalkeeper));
    }
}
