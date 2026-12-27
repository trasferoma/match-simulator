package org.tasktelemetry.matchsimulator.league.records;

import java.util.ArrayList;
import java.util.List;

import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutStage;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch;
import org.tasktelemetry.matchsimulator.summary.ContourCounters;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.ScoredGoal;
import org.tasktelemetry.matchsimulator.summary.Suspension;
import org.tasktelemetry.matchsimulator.summary.TeamStatistics;

public final class RecordMatches {

    public static final String USER_TEAM = "Rovigo";
    public static final String OPPONENT_TEAM = "Adria";

    public static final ContourCounters USER_CONTOUR =
            new ContourCounters(7, 0, 11, 2, 1, 3, 0, 1, 1, 1, 0, 0);
    public static final TeamStatistics USER_STATISTICS =
            new TeamStatistics(14, 6, 1.75, 3000, USER_CONTOUR);
    public static final ContourCounters OPPONENT_CONTOUR =
            new ContourCounters(4, 0, 13, 3, 0, 2, 0, 0, 2, 0, 0, 0);
    public static final TeamStatistics OPPONENT_STATISTICS =
            new TeamStatistics(9, 4, 0.85, 2400, OPPONENT_CONTOUR);

    private static final long SEED = 42L;
    private static final int DEFAULT_GOAL_SECONDS = 600;
    private static final int SUSPENSION_SECONDS = 1200;
    private static final int SHOOTOUT_WINNER_GOALS = 5;
    private static final int SHOOTOUT_LOSER_GOALS = 4;

    private final MatchSide userSide;
    private final List<ScoredGoal> goals = new ArrayList<>();
    private Squad userSquad = TestSquads.squad(USER_TEAM);
    private Squad opponentSquad = TestSquads.squad(OPPONENT_TEAM);
    private MatchCompetition competition = MatchCompetition.LEAGUE;
    private int round = 1;
    private TeamStatistics userStatistics = USER_STATISTICS;
    private TeamStatistics opponentStatistics = OPPONENT_STATISTICS;
    private Score suspensionScore;
    private MatchSide shootoutWinner;

    private RecordMatches(MatchSide userSide) {
        this.userSide = userSide;
    }

    public static RecordMatches userAtHome() {
        return new RecordMatches(MatchSide.HOME);
    }

    public static RecordMatches userAway() {
        return new RecordMatches(MatchSide.AWAY);
    }

    public static ContourCounters contour(int yellowCards, int redCards, int injuries) {
        return new ContourCounters(0, 0, 0, yellowCards, redCards, 0, 0, 0, injuries, redCards, 0, 0);
    }

    public RecordMatches between(Squad user, Squad opponent) {
        userSquad = user;
        opponentSquad = opponent;
        return this;
    }

    public RecordMatches inCup() {
        competition = MatchCompetition.CUP;
        return this;
    }

    public RecordMatches inRound(int newRound) {
        round = newRound;
        return this;
    }

    public RecordMatches goalFor() {
        return goalFor(MatchPeriod.FIRST_HALF, DEFAULT_GOAL_SECONDS);
    }

    public RecordMatches goalAgainst() {
        return goalAgainst(MatchPeriod.FIRST_HALF, DEFAULT_GOAL_SECONDS);
    }

    public RecordMatches goalFor(MatchPeriod period, int seconds) {
        MatchTime time = new MatchTime(period, seconds);
        return withGoal(userSide, time, false);
    }

    public RecordMatches goalAgainst(MatchPeriod period, int seconds) {
        MatchTime time = new MatchTime(period, seconds);
        MatchSide opponentSide = userSide.opposite();
        return withGoal(opponentSide, time, false);
    }

    public RecordMatches penaltyGoalFor(MatchPeriod period, int seconds) {
        MatchTime time = new MatchTime(period, seconds);
        return withGoal(userSide, time, true);
    }

    public RecordMatches penaltyGoalAgainst(MatchPeriod period, int seconds) {
        MatchTime time = new MatchTime(period, seconds);
        MatchSide opponentSide = userSide.opposite();
        return withGoal(opponentSide, time, true);
    }

    public RecordMatches goals(String sequence) {
        for (char scorer : sequence.toCharArray()) {
            addGoalOf(scorer);
        }
        return this;
    }

    public RecordMatches userStatistics(TeamStatistics statistics) {
        userStatistics = statistics;
        return this;
    }

    public RecordMatches opponentStatistics(TeamStatistics statistics) {
        opponentStatistics = statistics;
        return this;
    }

    public RecordMatches suspended(int officialGoalsFor, int officialGoalsAgainst) {
        suspensionScore = bySide(officialGoalsFor, officialGoalsAgainst);
        return this;
    }

    public RecordMatches wonOnShootout() {
        shootoutWinner = userSide;
        return this;
    }

    public RecordMatches lostOnShootout() {
        shootoutWinner = userSide.opposite();
        return this;
    }

    public UserMatch userMatch() {
        Squad home = userSide == MatchSide.HOME ? userSquad : opponentSquad;
        Squad away = userSide == MatchSide.HOME ? opponentSquad : userSquad;
        SideSelection selection = SideSelection.free();
        List<Player> youth = List.of();
        return new UserMatch(round, home, away, SEED, userSide, selection, selection, youth, competition);
    }

    public MatchSummary summary() {
        TeamStatistics home = userSide == MatchSide.HOME ? userStatistics : opponentStatistics;
        TeamStatistics away = userSide == MatchSide.HOME ? opponentStatistics : userStatistics;
        Suspension suspension = suspension();
        MatchSummary summary = new MatchSummary(goals, home, away, suspension);
        if (competition != MatchCompetition.CUP || suspension != null) {
            return summary;
        }
        return withCupOutcome(summary);
    }

    private void addGoalOf(char scorer) {
        switch (scorer) {
            case 'F' -> goalFor();
            case 'A' -> goalAgainst();
            default -> throw new IllegalArgumentException("a goal is F (for) or A (against), was " + scorer);
        }
    }

    private RecordMatches withGoal(MatchSide side, MatchTime time, boolean penalty) {
        Squad squad = side == userSide ? userSquad : opponentSquad;
        Player scorer = squad.players().getLast();
        ScoredGoal goal = new ScoredGoal(side, scorer, time, penalty);
        goals.add(goal);
        return this;
    }

    private Score bySide(int goalsFor, int goalsAgainst) {
        return userSide == MatchSide.HOME
                ? new Score(goalsFor, goalsAgainst)
                : new Score(goalsAgainst, goalsFor);
    }

    private Suspension suspension() {
        if (suspensionScore == null) {
            return null;
        }
        MatchSide responsible = suspensionScore.leadOf(userSide) >= 0 ? userSide.opposite() : userSide;
        MatchTime time = new MatchTime(MatchPeriod.SECOND_HALF, SUSPENSION_SECONDS);
        return new Suspension(responsible, suspensionScore, time);
    }

    private MatchSummary withCupOutcome(MatchSummary summary) {
        Score score = summary.fieldScore();
        if (shootoutWinner != null) {
            KnockoutResult shootout = shootoutAfter(score);
            return summary.withKnockoutResult(shootout);
        }
        if (score.home() == score.away()) {
            return summary;
        }
        MatchSide winner = score.home() > score.away() ? MatchSide.HOME : MatchSide.AWAY;
        KnockoutResult result = new KnockoutResult(winner, score.home(), score.away(),
                KnockoutStage.REGULATION_TIME, 0, 0);
        return summary.withKnockoutResult(result);
    }

    private KnockoutResult shootoutAfter(Score score) {
        int homeShootoutGoals = shootoutWinner == MatchSide.HOME ? SHOOTOUT_WINNER_GOALS : SHOOTOUT_LOSER_GOALS;
        int awayShootoutGoals = shootoutWinner == MatchSide.AWAY ? SHOOTOUT_WINNER_GOALS : SHOOTOUT_LOSER_GOALS;
        return new KnockoutResult(shootoutWinner, score.home(), score.away(), KnockoutStage.SHOOTOUT,
                homeShootoutGoals, awayShootoutGoals);
    }
}
