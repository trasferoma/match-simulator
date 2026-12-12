package org.tasktelemetry.matchsimulator.league.standings;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

public final class StandingsCalculator {

    private static final int WIN_POINTS = 3;
    private static final int DRAW_POINTS = 1;

    private final StandingsTieBreaker tieBreaker;

    public StandingsCalculator() {
        this.tieBreaker = new StandingsTieBreaker();
    }

    public StandingsCalculator(StandingsTieBreaker tieBreaker) {
        this.tieBreaker = Objects.requireNonNull(tieBreaker, "standings tie breaker must not be null");
    }

    public Standings calculate(Season season, LeagueGroup group) {
        Objects.requireNonNull(season, "season must not be null");
        List<MatchResult> results = season.resultsOf(group);
        long seed = season.league().seed();
        return calculate(group, results, seed);
    }

    public Standings calculateThroughRound(Season season, LeagueGroup group, int throughRound) {
        Objects.requireNonNull(season, "season must not be null");
        List<MatchResult> results = season.resultsOf(group, throughRound);
        long seed = season.league().seed();
        return calculate(group, results, seed);
    }

    private Standings calculate(LeagueGroup group, List<MatchResult> results, long seed) {
        List<StandingsRow> unranked = buildRowsInGroupOrder(group, results);
        List<StandingsRow> ordered = tieBreaker.order(unranked, seed);
        List<StandingsRow> ranked = assignPositions(ordered);
        return new Standings(ranked);
    }

    private List<StandingsRow> buildRowsInGroupOrder(LeagueGroup group, List<MatchResult> results) {
        List<LeagueTeam> teams = group.teams();
        int teamCount = teams.size();
        return IntStream.range(0, teamCount)
                .mapToObj(index -> buildRowOfTeamAt(index, teams, results))
                .toList();
    }

    private StandingsRow buildRowOfTeamAt(int index, List<LeagueTeam> teams, List<MatchResult> results) {
        LeagueTeam team = teams.get(index);
        int groupOrderPosition = index + 1;
        return buildRow(team, results, groupOrderPosition);
    }

    private StandingsRow buildRow(LeagueTeam team, List<MatchResult> results, int groupOrderPosition) {
        String name = team.name();
        List<Score> scores = results.stream()
                .filter(result -> isPlayedBy(name, result))
                .map(result -> scoreOf(name, result))
                .toList();
        int wins = countOf(scores, Score::isWin);
        int draws = countOf(scores, Score::isDraw);
        int losses = countOf(scores, Score::isLoss);
        int goalsFor = scores.stream()
                .mapToInt(Score::scored)
                .sum();
        int goalsAgainst = scores.stream()
                .mapToInt(Score::conceded)
                .sum();
        int points = wins * WIN_POINTS + draws * DRAW_POINTS;
        TeamTier tier = team.tier();
        int played = scores.size();
        return new StandingsRow(groupOrderPosition, name, tier, played, wins, draws, losses, goalsFor, goalsAgainst,
                points);
    }

    private List<StandingsRow> assignPositions(List<StandingsRow> ordered) {
        int rowCount = ordered.size();
        return IntStream.range(0, rowCount)
                .mapToObj(index -> ordered.get(index).withPosition(index + 1))
                .toList();
    }

    private boolean isPlayedBy(String teamName, MatchResult result) {
        return result.home().equals(teamName) || result.away().equals(teamName);
    }

    private Score scoreOf(String teamName, MatchResult result) {
        boolean playedAtHome = result.home().equals(teamName);
        int scored = playedAtHome ? result.homeGoals() : result.awayGoals();
        int conceded = playedAtHome ? result.awayGoals() : result.homeGoals();
        return new Score(scored, conceded);
    }

    private int countOf(List<Score> scores, Predicate<Score> condition) {
        long count = scores.stream()
                .filter(condition)
                .count();
        return Math.toIntExact(count);
    }

    private record Score(int scored, int conceded) {

        boolean isWin() {
            return scored > conceded;
        }

        boolean isDraw() {
            return scored == conceded;
        }

        boolean isLoss() {
            return scored < conceded;
        }
    }
}
