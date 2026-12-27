package org.tasktelemetry.matchsimulator.league.records;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch;
import org.tasktelemetry.matchsimulator.summary.ContourCounters;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.ScoredGoal;
import org.tasktelemetry.matchsimulator.summary.TeamStatistics;

public class CareerProgressUpdater {

    private static final int WIN_POINTS = 3;
    private static final int DRAW_POINTS = 1;

    private final ComebackCalculator comebackCalculator;
    private final RecordProfile profile;

    public CareerProgressUpdater(ComebackCalculator comebackCalculator, RecordProfile profile) {
        this.comebackCalculator = Objects.requireNonNull(comebackCalculator, "comeback calculator must not be null");
        this.profile = Objects.requireNonNull(profile, "record profile must not be null");
    }

    public static CareerProgressUpdater standard() {
        ComebackCalculator comebackCalculator = new ComebackCalculator();
        RecordProfile profile = RecordProfile.defaults();
        return new CareerProgressUpdater(comebackCalculator, profile);
    }

    public CareerProgress withResult(CareerProgress progress, PlayedResult result) {
        Objects.requireNonNull(progress, "career progress must not be null");
        Objects.requireNonNull(result, "played result must not be null");
        int matchNumber = progress.matchesPlayed() + 1;
        Map<StreakKind, Streak> streaks = streaksAfter(progress.streaks(), result, matchNumber);
        SeasonCounters resultCounters = resultCountersOf(result);
        SeasonCounters seasonCounters = progress.seasonCounters().plus(resultCounters);
        SortedMap<RecordKey, Integer> additions = resultTotalsOf(result);
        CareerTotals totals = progress.totals().plus(additions);
        return progress.withPlayedMatch(streaks, seasonCounters, totals);
    }

    public CareerProgress withMatch(CareerProgress progress, UserMatch match, MatchSummary summary) {
        PlayedResult result = PlayedResult.of(match, summary);
        CareerProgress afterResult = withResult(progress, result);
        MatchSide userSide = match.userSide();
        SeasonCounters disciplinary = disciplinaryCountersOf(result.competition(), userSide, summary);
        SeasonCounters seasonCounters = afterResult.seasonCounters().plus(disciplinary);
        SortedMap<RecordKey, Integer> additions = matchTotalsOf(userSide, summary);
        CareerTotals totals = afterResult.totals().plus(additions);
        return afterResult.withSeasonCounters(seasonCounters).withTotals(totals);
    }

    private Map<StreakKind, Streak> streaksAfter(Map<StreakKind, Streak> previous, PlayedResult result,
            int matchNumber) {
        Map<StreakKind, Streak> ongoing = new EnumMap<>(StreakKind.class);
        for (StreakKind kind : StreakKind.values()) {
            if (kind.isExtendedBy(result)) {
                Streak extended = extendedStreak(previous, kind, matchNumber);
                ongoing.put(kind, extended);
            }
        }
        return ongoing;
    }

    private Streak extendedStreak(Map<StreakKind, Streak> previous, StreakKind kind, int matchNumber) {
        Streak current = previous.get(kind);
        return current == null ? Streak.startingAt(matchNumber) : current.extended();
    }

    private SeasonCounters resultCountersOf(PlayedResult result) {
        if (result.competition() != MatchCompetition.LEAGUE) {
            return SeasonCounters.none();
        }
        int cleanSheets = oneIf(result.goalsAgainst() == 0);
        int failedToScore = oneIf(result.goalsFor() == 0);
        return new SeasonCounters(cleanSheets, failedToScore, 0, 0, 0);
    }

    private SeasonCounters disciplinaryCountersOf(MatchCompetition competition, MatchSide userSide,
            MatchSummary summary) {
        if (competition != MatchCompetition.LEAGUE) {
            return SeasonCounters.none();
        }
        ContourCounters contour = summary.statisticsOf(userSide).contour();
        return new SeasonCounters(0, 0, contour.yellowCards(), contour.redCards(), contour.injuries());
    }

    private SortedMap<RecordKey, Integer> resultTotalsOf(PlayedResult result) {
        Map<RecordKind, Integer> amounts = new EnumMap<>(RecordKind.class);
        addOutcomeAmounts(amounts, result);
        switch (result.competition()) {
            case LEAGUE -> addLeagueAmounts(amounts, result);
            case CUP -> addCupAmounts(amounts, result);
        }
        return nonZeroTotalsOf(amounts);
    }

    private void addOutcomeAmounts(Map<RecordKind, Integer> amounts, PlayedResult result) {
        boolean won = result.goalsFor() > result.goalsAgainst();
        boolean drawn = result.goalsFor() == result.goalsAgainst();
        boolean lost = result.goalsFor() < result.goalsAgainst();
        amounts.put(RecordKind.TOTAL_MATCHES_PLAYED, 1);
        countIf(amounts, RecordKind.TOTAL_WINS, won);
        countIf(amounts, RecordKind.TOTAL_DRAWS, drawn);
        countIf(amounts, RecordKind.TOTAL_DEFEATS, lost);
        countIf(amounts, RecordKind.TOTAL_UNBEATEN_MATCHES, !lost);
        amounts.put(RecordKind.TOTAL_GOALS_SCORED, result.goalsFor());
        amounts.put(RecordKind.TOTAL_GOALS_CONCEDED, result.goalsAgainst());
        countIf(amounts, RecordKind.TOTAL_CLEAN_SHEETS, result.goalsAgainst() == 0);
        countIf(amounts, RecordKind.TOTAL_SCORELESS_MATCHES, result.goalsFor() == 0);
    }

    private void addLeagueAmounts(Map<RecordKind, Integer> amounts, PlayedResult result) {
        boolean won = result.goalsFor() > result.goalsAgainst();
        boolean drawn = result.goalsFor() == result.goalsAgainst();
        boolean lost = result.goalsFor() < result.goalsAgainst();
        boolean atHome = result.atHome();
        RecordKind wins = atHome ? RecordKind.TOTAL_HOME_WINS : RecordKind.TOTAL_AWAY_WINS;
        RecordKind draws = atHome ? RecordKind.TOTAL_HOME_DRAWS : RecordKind.TOTAL_AWAY_DRAWS;
        RecordKind defeats = atHome ? RecordKind.TOTAL_HOME_DEFEATS : RecordKind.TOTAL_AWAY_DEFEATS;
        int points = won ? WIN_POINTS : DRAW_POINTS * oneIf(drawn);
        countIf(amounts, wins, won);
        countIf(amounts, draws, drawn);
        countIf(amounts, defeats, lost);
        amounts.put(RecordKind.TOTAL_POINTS, points);
    }

    private void addCupAmounts(Map<RecordKind, Integer> amounts, PlayedResult result) {
        boolean shootoutWon = result.shootoutWon().filter(Boolean.TRUE::equals).isPresent();
        boolean shootoutLost = result.shootoutWon().filter(Boolean.FALSE::equals).isPresent();
        countIf(amounts, RecordKind.TOTAL_CUP_MATCHES_WON, result.goalsFor() > result.goalsAgainst());
        countIf(amounts, RecordKind.TOTAL_CUP_MATCHES_LOST, result.goalsFor() < result.goalsAgainst());
        countIf(amounts, RecordKind.TOTAL_CUP_SHOOTOUTS_WON, shootoutWon);
        countIf(amounts, RecordKind.TOTAL_CUP_SHOOTOUTS_LOST, shootoutLost);
    }

    private SortedMap<RecordKey, Integer> matchTotalsOf(MatchSide userSide, MatchSummary summary) {
        MatchSide opponentSide = userSide.opposite();
        Map<RecordKind, Integer> amounts = new EnumMap<>(RecordKind.class);
        TeamStatistics userStatistics = summary.statisticsOf(userSide);
        addUserStatistics(amounts, userStatistics);
        TeamStatistics opponentStatistics = summary.statisticsOf(opponentSide);
        addOpponentStatistics(amounts, opponentStatistics);
        int penaltyGoalsScored = penaltyGoalsOf(summary.goals(), userSide);
        amounts.put(RecordKind.TOTAL_PENALTY_GOALS_SCORED, penaltyGoalsScored);
        int penaltyGoalsConceded = penaltyGoalsOf(summary.goals(), opponentSide);
        amounts.put(RecordKind.TOTAL_PENALTY_GOALS_CONCEDED, penaltyGoalsConceded);
        addComebackAmounts(amounts, summary, userSide);
        return nonZeroTotalsOf(amounts);
    }

    private void addUserStatistics(Map<RecordKind, Integer> amounts, TeamStatistics statistics) {
        ContourCounters contour = statistics.contour();
        int expectedGoals = RecordUnit.valueOfExpectedGoals(statistics.expectedGoals());
        amounts.put(RecordKind.TOTAL_SHOTS, statistics.shots());
        amounts.put(RecordKind.TOTAL_SHOTS_ON_TARGET, statistics.shotsOnTarget());
        amounts.put(RecordKind.TOTAL_EXPECTED_GOALS, expectedGoals);
        amounts.put(RecordKind.TOTAL_YELLOW_CARDS, contour.yellowCards());
        amounts.put(RecordKind.TOTAL_RED_CARDS, contour.redCards());
        amounts.put(RecordKind.TOTAL_INJURIES, contour.injuries());
        amounts.put(RecordKind.TOTAL_CORNERS, contour.corners());
        amounts.put(RecordKind.TOTAL_FOULS_COMMITTED, contour.fouls());
        amounts.put(RecordKind.TOTAL_OFFSIDES, contour.offsides());
        amounts.put(RecordKind.TOTAL_PENALTIES_AWARDED, contour.penalties());
    }

    private void addOpponentStatistics(Map<RecordKind, Integer> amounts, TeamStatistics statistics) {
        ContourCounters contour = statistics.contour();
        int expectedGoals = RecordUnit.valueOfExpectedGoals(statistics.expectedGoals());
        amounts.put(RecordKind.TOTAL_SHOTS_CONCEDED, statistics.shots());
        amounts.put(RecordKind.TOTAL_SHOTS_ON_TARGET_CONCEDED, statistics.shotsOnTarget());
        amounts.put(RecordKind.TOTAL_EXPECTED_GOALS_CONCEDED, expectedGoals);
        amounts.put(RecordKind.TOTAL_CORNERS_CONCEDED, contour.corners());
        amounts.put(RecordKind.TOTAL_FOULS_SUFFERED, contour.fouls());
        amounts.put(RecordKind.TOTAL_PENALTIES_CONCEDED, contour.penalties());
    }

    private void addComebackAmounts(Map<RecordKind, Integer> amounts, MatchSummary summary, MatchSide userSide) {
        Comebacks comebacks = comebackCalculator.comebacksOf(summary, userSide);
        boolean made = profile.admits(RecordKind.BIGGEST_COMEBACK, comebacks.made());
        boolean conceded = profile.admits(RecordKind.BIGGEST_COMEBACK_CONCEDED, comebacks.conceded());
        countIf(amounts, RecordKind.TOTAL_COMEBACKS, made);
        countIf(amounts, RecordKind.TOTAL_COMEBACKS_CONCEDED, conceded);
    }

    private int penaltyGoalsOf(List<ScoredGoal> goals, MatchSide side) {
        long penaltyGoals = goals.stream()
                .filter(ScoredGoal::penalty)
                .filter(goal -> goal.side() == side)
                .count();
        return Math.toIntExact(penaltyGoals);
    }

    private SortedMap<RecordKey, Integer> nonZeroTotalsOf(Map<RecordKind, Integer> amounts) {
        SortedMap<RecordKey, Integer> totals = new TreeMap<>();
        amounts.forEach((kind, amount) -> putTotal(totals, kind, amount));
        totals.values().removeIf(amount -> amount == 0);
        return totals;
    }

    private void putTotal(SortedMap<RecordKey, Integer> totals, RecordKind kind, int amount) {
        RecordKey key = RecordKey.of(kind);
        totals.put(key, amount);
    }

    private void countIf(Map<RecordKind, Integer> amounts, RecordKind kind, boolean counted) {
        int amount = oneIf(counted);
        amounts.put(kind, amount);
    }

    private int oneIf(boolean counted) {
        return counted ? 1 : 0;
    }
}
