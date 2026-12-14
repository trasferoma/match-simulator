package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

public final class MatchRevenueRule {

    private static final double PERCENT_DIVISOR = 100.0;
    private static final double NEUTRAL_FACTOR = 1.0;
    private static final int FIRST_ROUND = 1;

    private final ClubFinanceProfile clubs;
    private final RevenueProfile revenue;
    private final RivalryRule rivalryRule;
    private final StandingsCalculator standingsCalculator;

    private MatchRevenueRule(ClubFinanceProfile clubs, RevenueProfile revenue, RivalryRule rivalryRule,
            StandingsCalculator standingsCalculator) {
        this.clubs = clubs;
        this.revenue = revenue;
        this.rivalryRule = rivalryRule;
        this.standingsCalculator = standingsCalculator;
    }

    public static MatchRevenueRule of(ClubFinanceProfile clubs, RevenueProfile revenue, RivalryRule rivalryRule) {
        Objects.requireNonNull(clubs, "club finance profile must not be null");
        Objects.requireNonNull(revenue, "revenue profile must not be null");
        Objects.requireNonNull(rivalryRule, "rivalry rule must not be null");
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        return new MatchRevenueRule(clubs, revenue, rivalryRule, standingsCalculator);
    }

    public int revenueOf(Season season, Fixture fixture, int round) {
        int baseGate = baseGateOf(season, fixture);
        double multiplier = totalMultiplierOf(season, fixture, round);
        long amount = Math.round(baseGate * multiplier);
        return Math.toIntExact(amount);
    }

    public double totalMultiplierOf(Season season, Fixture fixture, int round) {
        LeagueGroup group = homeGroupOf(season, fixture);
        double sizeMultiplier = sizeMultiplierOf(season, group, fixture.home());
        double matchFactor = cappedMatchFactorOf(season, group, fixture, round);
        return sizeMultiplier * matchFactor;
    }

    private int baseGateOf(Season season, Fixture fixture) {
        int seriesRank = homeSeriesRankOf(season, fixture);
        return revenue.baseGateOf(seriesRank);
    }

    private int homeSeriesRankOf(Season season, Fixture fixture) {
        SeriesLadder ladder = SeriesLadder.of(season.league());
        LeagueGroup group = ladder.groupOf(fixture.home());
        return ladder.rankOf(group);
    }

    private LeagueGroup homeGroupOf(Season season, Fixture fixture) {
        SeriesLadder ladder = SeriesLadder.of(season.league());
        return ladder.groupOf(fixture.home());
    }

    private double sizeMultiplierOf(Season season, LeagueGroup group, String homeTeam) {
        SeriesLadder ladder = SeriesLadder.of(season.league());
        int seriesRank = ladder.rankOf(group);
        ClubAccount account = season.economy().account(homeTeam);
        ClubSize size = account.size();
        return clubs.multiplierOf(seriesRank, size);
    }

    private double cappedMatchFactorOf(Season season, LeagueGroup group, Fixture fixture, int round) {
        String homeTeam = fixture.home();
        double positionFactor = positionFactorOf(season, group, homeTeam, round);
        double streakFactor = streakFactorOf(season, group, homeTeam, round);
        double rivalryFactor = rivalryFactorOf(season, fixture, round);
        double combinedFactor = positionFactor * streakFactor * rivalryFactor;
        return limitToTotalCap(combinedFactor);
    }

    private double positionFactorOf(Season season, LeagueGroup group, String homeTeam, int round) {
        if (hasNoPastRounds(round)) {
            return NEUTRAL_FACTOR;
        }
        StandingsBeforeRound table = StandingsBeforeRound.of(standingsCalculator, season, group, round);
        int position = table.positionOf(homeTeam);
        int teamsBelow = table.teamCount() - position;
        int teamsBelowTheLeader = table.teamCount() - 1;
        double standingFraction = (double) teamsBelow / teamsBelowTheLeader;
        double positionPercent = revenue.positionMaxPercent() * standingFraction;
        return factorOfPercent(positionPercent);
    }

    private double streakFactorOf(Season season, LeagueGroup group, String homeTeam, int round) {
        int previousRounds = round - 1;
        List<MatchResult> previousResults = season.resultsOf(group, previousRounds);
        int wins = winningStreakOf(homeTeam, previousResults);
        double uncappedPercent = wins * revenue.streakPercentPerWin();
        double streakPercent = Math.min(uncappedPercent, revenue.streakMaxPercent());
        return factorOfPercent(streakPercent);
    }

    private double rivalryFactorOf(Season season, Fixture fixture, int round) {
        boolean isRivalry = rivalryRule.isRivalry(season, fixture, round);
        if (!isRivalry) {
            return NEUTRAL_FACTOR;
        }
        return factorOfPercent(revenue.rivalryPercent());
    }

    private double limitToTotalCap(double combinedFactor) {
        double capFactor = factorOfPercent(revenue.totalCapPercent());
        return Math.min(combinedFactor, capFactor);
    }

    private boolean hasNoPastRounds(int round) {
        return round == FIRST_ROUND;
    }

    private int winningStreakOf(String teamName, List<MatchResult> previousResults) {
        List<MatchResult> played = previousResults.stream()
                .filter(result -> isPlayedBy(teamName, result))
                .toList();
        int streak = 0;
        for (int index = played.size() - 1; index >= 0; index--) {
            MatchResult result = played.get(index);
            if (!isWonBy(teamName, result)) {
                break;
            }
            streak++;
        }
        return streak;
    }

    private boolean isPlayedBy(String teamName, MatchResult result) {
        return result.home().equals(teamName) || result.away().equals(teamName);
    }

    private boolean isWonBy(String teamName, MatchResult result) {
        boolean playedAtHome = result.home().equals(teamName);
        int scored = playedAtHome ? result.homeGoals() : result.awayGoals();
        int conceded = playedAtHome ? result.awayGoals() : result.homeGoals();
        return scored > conceded;
    }

    private double factorOfPercent(double percent) {
        return NEUTRAL_FACTOR + percent / PERCENT_DIVISOR;
    }
}
