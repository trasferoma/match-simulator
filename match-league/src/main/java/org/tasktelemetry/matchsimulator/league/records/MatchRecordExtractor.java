package org.tasktelemetry.matchsimulator.league.records;

import java.util.EnumMap;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch;
import org.tasktelemetry.matchsimulator.summary.ContourCounters;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.ScoredGoal;
import org.tasktelemetry.matchsimulator.summary.TeamStatistics;

public class MatchRecordExtractor {

    private final RecordProfile profile;
    private final ComebackCalculator comebackCalculator;

    public MatchRecordExtractor(RecordProfile profile, ComebackCalculator comebackCalculator) {
        this.profile = Objects.requireNonNull(profile, "record profile must not be null");
        this.comebackCalculator = Objects.requireNonNull(comebackCalculator, "comeback calculator must not be null");
    }

    public List<RecordCandidate> candidatesOf(UserMatch match, MatchSummary summary, int seasonNumber) {
        PlayedResult result = PlayedResult.of(match, summary);
        if (summary.isSuspended()) {
            return List.of();
        }
        RecordHolder holder = holderOf(match, result, seasonNumber);
        MatchSide userSide = match.userSide();
        List<RecordCandidate> fromResult = resultCandidates(result, holder);
        Map<RecordKind, Integer> playMeasures = playMeasuresOf(summary, userSide);
        List<RecordCandidate> fromPlay = admittedCandidates(playMeasures, holder);
        return joined(fromResult, fromPlay);
    }

    public List<RecordCandidate> resultCandidates(PlayedResult result, RecordHolder holder) {
        Objects.requireNonNull(result, "played result must not be null");
        Objects.requireNonNull(holder, "record holder must not be null");
        Map<RecordKind, Integer> measures = resultMeasuresOf(result);
        return admittedCandidates(measures, holder);
    }

    private RecordHolder holderOf(UserMatch match, PlayedResult result, int seasonNumber) {
        MatchSide userSide = match.userSide();
        MatchSide opponentSide = userSide.opposite();
        Squad userSquad = squadOf(match, userSide);
        Squad opponentSquad = squadOf(match, opponentSide);
        String teamName = userSquad.name();
        String opponentName = opponentSquad.name();
        MatchReference reference = new MatchReference(opponentName, result.goalsFor(), result.goalsAgainst(),
                result.competition(), result.atHome());
        return RecordHolder.ofMatch(teamName, seasonNumber, reference);
    }

    private Squad squadOf(UserMatch match, MatchSide side) {
        return switch (side) {
            case HOME -> match.home();
            case AWAY -> match.away();
        };
    }

    private Map<RecordKind, Integer> resultMeasuresOf(PlayedResult result) {
        int margin = result.goalsFor() - result.goalsAgainst();
        int totalGoals = result.goalsFor() + result.goalsAgainst();
        RecordKind venueWinMargin = venueWinMarginKindOf(result);
        RecordKind venueDefeatMargin = venueDefeatMarginKindOf(result);
        Map<RecordKind, Integer> measures = new EnumMap<>(RecordKind.class);
        measures.put(RecordKind.WIN_MARGIN, margin);
        measures.put(venueWinMargin, margin);
        measures.put(RecordKind.DEFEAT_MARGIN, -margin);
        measures.put(venueDefeatMargin, -margin);
        measures.put(RecordKind.MOST_GOALS_SCORED, result.goalsFor());
        measures.put(RecordKind.MOST_GOALS_CONCEDED, result.goalsAgainst());
        measures.put(RecordKind.MOST_GOALS_IN_MATCH, totalGoals);
        if (margin == 0) {
            measures.put(RecordKind.HIGHEST_SCORING_DRAW, totalGoals);
        }
        return measures;
    }

    private RecordKind venueWinMarginKindOf(PlayedResult result) {
        if (result.competition() == MatchCompetition.CUP) {
            return RecordKind.CUP_WIN_MARGIN;
        }
        return result.atHome() ? RecordKind.HOME_WIN_MARGIN : RecordKind.AWAY_WIN_MARGIN;
    }

    private RecordKind venueDefeatMarginKindOf(PlayedResult result) {
        if (result.competition() == MatchCompetition.CUP) {
            return RecordKind.CUP_DEFEAT_MARGIN;
        }
        return result.atHome() ? RecordKind.HOME_DEFEAT_MARGIN : RecordKind.AWAY_DEFEAT_MARGIN;
    }

    private Map<RecordKind, Integer> playMeasuresOf(MatchSummary summary, MatchSide userSide) {
        MatchSide opponentSide = userSide.opposite();
        Map<RecordKind, Integer> comebacks = comebackMeasuresOf(summary, userSide);
        Map<RecordKind, Integer> scoredInstants = goalTimeMeasuresOf(summary, userSide,
                RecordKind.FASTEST_GOAL_SCORED, RecordKind.LATEST_GOAL_SCORED);
        Map<RecordKind, Integer> concededInstants = goalTimeMeasuresOf(summary, opponentSide,
                RecordKind.FASTEST_GOAL_CONCEDED, RecordKind.LATEST_GOAL_CONCEDED);
        Map<RecordKind, Integer> statistics = statisticsMeasuresOf(summary, userSide);
        Map<RecordKind, Integer> measures = new EnumMap<>(RecordKind.class);
        measures.putAll(comebacks);
        measures.putAll(scoredInstants);
        measures.putAll(concededInstants);
        measures.putAll(statistics);
        return measures;
    }

    private Map<RecordKind, Integer> comebackMeasuresOf(MatchSummary summary, MatchSide userSide) {
        Comebacks comebacks = comebackCalculator.comebacksOf(summary, userSide);
        Map<RecordKind, Integer> measures = new EnumMap<>(RecordKind.class);
        measures.put(RecordKind.BIGGEST_COMEBACK, comebacks.made());
        measures.put(RecordKind.BIGGEST_COMEBACK_CONCEDED, comebacks.conceded());
        return measures;
    }

    private Map<RecordKind, Integer> goalTimeMeasuresOf(MatchSummary summary, MatchSide scoringSide,
            RecordKind fastest, RecordKind latest) {
        IntSummaryStatistics instants = summary.goals()
                .stream()
                .filter(goal -> goal.side() == scoringSide)
                .map(ScoredGoal::time)
                .mapToInt(RecordUnit::valueOfInstant)
                .summaryStatistics();
        Map<RecordKind, Integer> measures = new EnumMap<>(RecordKind.class);
        if (instants.getCount() > 0) {
            measures.put(fastest, instants.getMin());
            measures.put(latest, instants.getMax());
        }
        return measures;
    }

    private Map<RecordKind, Integer> statisticsMeasuresOf(MatchSummary summary, MatchSide userSide) {
        TeamStatistics statistics = summary.statisticsOf(userSide);
        ContourCounters contour = statistics.contour();
        double possessionShare = summary.possessionShareOf(userSide);
        int possession = RecordUnit.valueOfPossession(possessionShare);
        int expectedGoals = RecordUnit.valueOfExpectedGoals(statistics.expectedGoals());
        Map<RecordKind, Integer> measures = new EnumMap<>(RecordKind.class);
        measures.put(RecordKind.MOST_SHOTS, statistics.shots());
        measures.put(RecordKind.FEWEST_SHOTS, statistics.shots());
        measures.put(RecordKind.MOST_SHOTS_ON_TARGET, statistics.shotsOnTarget());
        measures.put(RecordKind.FEWEST_SHOTS_ON_TARGET, statistics.shotsOnTarget());
        measures.put(RecordKind.HIGHEST_POSSESSION, possession);
        measures.put(RecordKind.LOWEST_POSSESSION, possession);
        measures.put(RecordKind.HIGHEST_EXPECTED_GOALS, expectedGoals);
        measures.put(RecordKind.LOWEST_EXPECTED_GOALS, expectedGoals);
        measures.put(RecordKind.MOST_YELLOW_CARDS, contour.yellowCards());
        measures.put(RecordKind.MOST_RED_CARDS, contour.redCards());
        measures.put(RecordKind.MOST_INJURIES, contour.injuries());
        return measures;
    }

    private List<RecordCandidate> admittedCandidates(Map<RecordKind, Integer> measures, RecordHolder holder) {
        return measures.entrySet()
                .stream()
                .filter(measure -> profile.admits(measure.getKey(), measure.getValue()))
                .map(measure -> candidateOf(measure, holder))
                .toList();
    }

    private RecordCandidate candidateOf(Map.Entry<RecordKind, Integer> measure, RecordHolder holder) {
        RecordKey key = RecordKey.of(measure.getKey());
        RecordMark mark = RecordMark.ofSingleEvent(measure.getValue(), holder);
        return new RecordCandidate(key, mark);
    }

    private List<RecordCandidate> joined(List<RecordCandidate> first, List<RecordCandidate> second) {
        return Stream.of(first, second)
                .flatMap(List::stream)
                .toList();
    }
}
