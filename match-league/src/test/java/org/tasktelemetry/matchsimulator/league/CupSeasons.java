package org.tasktelemetry.matchsimulator.league;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.cup.CupDraw;
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;

public final class CupSeasons {

    private static final int TEAMS_OF_THE_LEAGUE = 4;
    private static final int ROUNDS_OF_THE_LEAGUE = 6;
    private static final int ROUNDS_BEFORE_THE_FIRST_TURN = 2;
    private static final int ROUNDS_BEFORE_THE_FINAL = 5;
    private static final long TWO_SERIES_SEED = 7L;
    private static final int ROUNDS_OF_TWO_SERIES = 6;
    private static final int TEAMS_OF_TWO_SERIES = 8;
    private static final int ROUNDS_BEFORE_THE_FIRST_TURN_OF_TWO_SERIES = 1;

    public static final int NEVER = Integer.MAX_VALUE;

    private CupSeasons() {
    }

    public static League twoSeriesLeague(String userTeam) {
        LeagueGroup upper = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup lower = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(TWO_SERIES_SEED, List.of(upper, lower), userTeam);
    }

    public static Season finishedWithCup(League league, String userTeam, int turnOfDefeat) {
        List<List<MatchResult>> rounds = roundsWhereTheSmallerNameWins(league);
        Cup cup = cupWhereTheUserLosesInTurn(league, userTeam, turnOfDefeat);
        return new Season(league, rounds, Absences.none(), cup);
    }

    public static Season finishedWithoutCup(League league) {
        List<List<MatchResult>> rounds = roundsWhereTheSmallerNameWins(league);
        return new Season(league, rounds);
    }

    public static Season firstTurnWaiting(League league, Absences absences) {
        Cup cup = Cup.scheduled(CupSchedule.spreadOver(TEAMS_OF_THE_LEAGUE, ROUNDS_OF_THE_LEAGUE));
        List<List<MatchResult>> rounds = drawnRounds(league, ROUNDS_BEFORE_THE_FIRST_TURN);
        return new Season(league, rounds, absences, cup);
    }

    public static Season firstTurnWaitingInTwoSeries(League league) {
        CupSchedule schedule = CupSchedule.spreadOver(TEAMS_OF_TWO_SERIES, ROUNDS_OF_TWO_SERIES);
        Cup cup = Cup.scheduled(schedule);
        List<List<MatchResult>> rounds = roundsWhereTheSmallerNameWins(league,
                ROUNDS_BEFORE_THE_FIRST_TURN_OF_TWO_SERIES);
        return new Season(league, rounds, Absences.none(), cup);
    }

    public static Season finalWaitingWithTheUserEliminated(League league, String userTeam) {
        Season notStarted = Season.started(league);
        CupDraw draw = CupDrawer.standard().draw(league.seed(), 1, notStarted.cupSurvivors());
        List<CupTie> ties = draw.ties().stream()
                .map(fixture -> tieWonAgainstTheUser(fixture, userTeam))
                .toList();
        CupTurnResult firstTurn = new CupTurnResult(1, ties, draw.byes());
        CupSchedule schedule = CupSchedule.spreadOver(TEAMS_OF_THE_LEAGUE, ROUNDS_OF_THE_LEAGUE);
        Cup cup = Cup.scheduled(schedule).withClosedTurn(firstTurn);
        List<List<MatchResult>> rounds = drawnRounds(league, ROUNDS_BEFORE_THE_FINAL);
        return new Season(league, rounds, Absences.none(), cup);
    }

    private static List<List<MatchResult>> roundsWhereTheSmallerNameWins(League league) {
        return roundsWhereTheSmallerNameWins(league, ROUNDS_OF_TWO_SERIES);
    }

    private static List<List<MatchResult>> roundsWhereTheSmallerNameWins(League league, int roundCount) {
        return IntStream.rangeClosed(1, roundCount)
                .mapToObj(round -> resultsWhereTheSmallerNameWins(league, round))
                .toList();
    }

    private static List<MatchResult> resultsWhereTheSmallerNameWins(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> resultWhereTheSmallerNameWins(round, fixture))
                .toList();
    }

    private static MatchResult resultWhereTheSmallerNameWins(int round, Fixture fixture) {
        boolean homeWins = fixture.home().compareTo(fixture.away()) < 0;
        int homeGoals = homeWins ? 1 : 0;
        int awayGoals = homeWins ? 0 : 1;
        return new MatchResult(round, fixture.home(), fixture.away(), homeGoals, awayGoals);
    }

    private static Cup cupWhereTheUserLosesInTurn(League league, String userTeam, int turnOfDefeat) {
        List<String> teamsInLeagueOrder = league.groups().stream()
                .flatMap(group -> group.teamNames().stream())
                .toList();
        CupSchedule schedule = CupSchedule.spreadOver(teamsInLeagueOrder.size(), ROUNDS_OF_TWO_SERIES);
        Cup cup = Cup.scheduled(schedule);
        for (int turn = 1; turn <= schedule.turnCount(); turn++) {
            List<String> survivors = cup.survivors(teamsInLeagueOrder);
            CupDraw draw = CupDrawer.standard().draw(league.seed(), turn, survivors);
            CupTurnResult result = resultOfTurn(draw, userTeam, turnOfDefeat);
            cup = cup.withClosedTurn(result);
        }
        return cup;
    }

    private static CupTurnResult resultOfTurn(CupDraw draw, String userTeam, int turnOfDefeat) {
        boolean userLosesInThisTurn = draw.turn() >= turnOfDefeat;
        List<CupTie> ties = draw.ties().stream()
                .map(fixture -> tieOf(fixture, userTeam, userLosesInThisTurn))
                .toList();
        return new CupTurnResult(draw.turn(), ties, draw.byes());
    }

    private static CupTie tieOf(Fixture fixture, String userTeam, boolean userLoses) {
        boolean userPlays = fixture.home().equals(userTeam) || fixture.away().equals(userTeam);
        boolean homeWins = !userPlays || userLoses != fixture.home().equals(userTeam);
        String winner = homeWins ? fixture.home() : fixture.away();
        int homeGoals = homeWins ? 1 : 0;
        int awayGoals = homeWins ? 0 : 1;
        return new CupTie(fixture.home(), fixture.away(), homeGoals, awayGoals, 0, 0, winner,
                CupDecision.FULL_TIME);
    }

    private static CupTie tieWonAgainstTheUser(Fixture fixture, String userTeam) {
        if (fixture.home().equals(userTeam)) {
            return new CupTie(fixture.home(), fixture.away(), 0, 1, 0, 0, fixture.away(), CupDecision.FULL_TIME);
        }
        return new CupTie(fixture.home(), fixture.away(), 1, 0, 0, 0, fixture.home(), CupDecision.FULL_TIME);
    }

    private static List<List<MatchResult>> drawnRounds(League league, int roundCount) {
        List<List<MatchResult>> rounds = new ArrayList<>();
        for (int round = 1; round <= roundCount; round++) {
            rounds.add(drawsOfRound(league, round));
        }
        return rounds;
    }

    private static List<MatchResult> drawsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
    }
}
