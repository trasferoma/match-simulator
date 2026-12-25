package org.tasktelemetry.matchsimulator.calibration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.coach.config.TimingConfig;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.summary.ContourCounters;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.TeamStatistics;

public final class LeagueMetrics {

    private static final double PERCENT = 100.0;
    private static final double LOW_PERCENTILE = 0.10;
    private static final double HIGH_PERCENTILE = 0.90;
    private static final double MEDIAN = 0.50;
    private static final double TEAMS_PER_MATCH = 2.0;

    private final int finalPhaseStartMinute;

    public LeagueMetrics() {
        this(TimingConfig.defaults());
    }

    public LeagueMetrics(TimingConfig timing) {
        Objects.requireNonNull(timing, "timing must not be null");
        this.finalPhaseStartMinute = timing.finalPhaseStartMinute();
    }

    public MeasuredLeague measure(List<PlayedMatch> matches) {
        Objects.requireNonNull(matches, "matches must not be null");
        if (matches.isEmpty()) {
            throw new IllegalArgumentException("at least one match is needed to measure a league");
        }
        Map<BandedMetric, Double> values = measureBandedMetrics(matches);
        List<Double> possessionShares = listPossessionShares(matches);
        double possessionP10 = percentile(possessionShares, LOW_PERCENTILE);
        double possessionP90 = percentile(possessionShares, HIGH_PERCENTILE);
        List<PassTally> teamPasses = listTeamPasses(matches);
        double passCompletion = measurePassCompletion(teamPasses);
        double medianPasses = measureMedianPasses(teamPasses);
        Map<String, Double> orientation = measureOrientation(matches);
        return new MeasuredLeague(values, possessionP10, possessionP90, passCompletion, medianPasses, orientation);
    }

    private List<PassTally> listTeamPasses(List<PlayedMatch> matches) {
        return matches.stream()
                .flatMap(match -> Stream.of(match.homePasses(), match.awayPasses()))
                .toList();
    }

    private double measurePassCompletion(List<PassTally> teamPasses) {
        PassTally allPasses = teamPasses.stream()
                .reduce(PassTally::plus)
                .orElseThrow();
        return PERCENT * allPasses.completionShare();
    }

    private double measureMedianPasses(List<PassTally> teamPasses) {
        List<Double> attempted = teamPasses.stream()
                .map(passes -> (double) passes.attempted())
                .toList();
        return percentile(attempted, MEDIAN);
    }

    private Map<BandedMetric, Double> measureBandedMetrics(List<PlayedMatch> matches) {
        Map<BandedMetric, Double> values = new EnumMap<>(BandedMetric.class);
        for (BandedMetric metric : BandedMetric.values()) {
            double value = measureBandedMetric(metric, matches);
            values.put(metric, value);
        }
        return values;
    }

    private double measureBandedMetric(BandedMetric metric, List<PlayedMatch> matches) {
        return switch (metric) {
            case GOALS_PER_GAME -> averageOf(matches, match -> match.score().home() + match.score().away());
            case HOME_GOALS_PER_GAME -> averageOf(matches, match -> match.score().home());
            case AWAY_GOALS_PER_GAME -> averageOf(matches, match -> match.score().away());
            case HOME_WIN_PCT -> percentageOf(matches, this::isHomeWin);
            case DRAW_PCT -> percentageOf(matches, this::isDraw);
            case AWAY_WIN_PCT -> percentageOf(matches, this::isAwayWin);
            case SHOTS_PER_GAME -> averageOf(matches, match -> match.sumOfBothTeams(TeamStatistics::shots));
            case HOME_SHOTS_PER_GAME -> averageOf(matches, match -> match.summary().home().shots());
            case AWAY_SHOTS_PER_GAME -> averageOf(matches, match -> match.summary().away().shots());
        };
    }

    private boolean isSuspended(PlayedMatch match) {
        return match.summary().isSuspended();
    }

    private boolean isHomeWin(PlayedMatch match) {
        Score score = match.score();
        return score.home() > score.away();
    }

    private boolean isDraw(PlayedMatch match) {
        Score score = match.score();
        return score.home() == score.away();
    }

    private boolean isAwayWin(PlayedMatch match) {
        Score score = match.score();
        return score.home() < score.away();
    }

    private List<Double> listPossessionShares(List<PlayedMatch> matches) {
        List<Double> shares = new ArrayList<>();
        for (PlayedMatch match : matches) {
            MatchSummary summary = match.summary();
            double homeShare = summary.possessionShareOf(MatchSide.HOME);
            double awayShare = summary.possessionShareOf(MatchSide.AWAY);
            shares.add(PERCENT * homeShare);
            shares.add(PERCENT * awayShare);
        }
        return shares;
    }

    private Map<String, Double> measureOrientation(List<PlayedMatch> matches) {
        Map<String, Double> orientation = new LinkedHashMap<>();
        double shotsOnTarget = averageOf(matches, match -> match.sumOfBothTeams(TeamStatistics::shotsOnTarget));
        double expectedGoals = averageOf(matches,
                match -> match.sumOfBothTeamsAsDecimal(TeamStatistics::expectedGoals));
        double corners = averageContour(matches, ContourCounters::corners);
        double crosses = averageContour(matches, ContourCounters::crosses);
        double fouls = averageContour(matches, ContourCounters::fouls);
        double yellowCards = averageContour(matches, ContourCounters::yellowCards);
        double redCards = averageContour(matches, ContourCounters::redCards);
        double directRedCards = averageContour(matches, ContourCounters::directRedCards);
        double secondYellowCards = averageContour(matches, ContourCounters::secondYellowCards);
        double deflectedCrosses = averageContour(matches, ContourCounters::deflectedCrosses);
        double offsides = averageContour(matches, ContourCounters::offsides);
        double substitutions = averageContour(matches, ContourCounters::substitutions);
        double penalties = averageContour(matches, ContourCounters::penalties);
        double injuries = averageContour(matches, ContourCounters::injuries);
        double suspendedShare = percentageOf(matches, this::isSuspended);
        orientation.put("tiri in porta a partita", shotsOnTarget);
        orientation.put("xG a partita", expectedGoals);
        orientation.put("angoli a partita", corners);
        orientation.put("cross a partita", crosses);
        orientation.put("cross deviati in angolo a partita", deflectedCrosses);
        orientation.put("falli a partita", fouls);
        orientation.put("gialli a partita", yellowCards);
        orientation.put("rossi a partita", redCards);
        orientation.put("rossi diretti a partita", directRedCards);
        orientation.put("secondi gialli a partita", secondYellowCards);
        orientation.put("fuorigioco a partita", offsides);
        orientation.put("infortuni a partita", injuries);
        orientation.put("cambi a partita", substitutions);
        orientation.put("rigori a partita", penalties);
        orientation.put("partite sospese (%)", suspendedShare);
        orientation.putAll(measureCoachOrientation(matches));
        return orientation;
    }

    private Map<String, Double> measureCoachOrientation(List<PlayedMatch> matches) {
        Map<String, Double> orientation = new LinkedHashMap<>();
        double voluntary = averageInterventionsPerTeam(matches, VoluntaryInterventions::total);
        double styleChanges = averageInterventionsPerTeam(matches, VoluntaryInterventions::styleChanges);
        double substitutions = averageInterventionsPerTeam(matches, VoluntaryInterventions::substitutions);
        double moves = averageInterventionsPerTeam(matches, VoluntaryInterventions::moves);
        double firstHalfGoals = measureFirstHalfGoalsShare(matches);
        double lateGoals = measureLateGoalsShare(matches);
        orientation.put("cambi volontari per squadra", voluntary);
        orientation.put("di cui cambi di stile", styleChanges);
        orientation.put("di cui sostituzioni", substitutions);
        orientation.put("di cui spostamenti", moves);
        orientation.put("gol nel primo tempo (%)", firstHalfGoals);
        orientation.put("gol nel finale (%)", lateGoals);
        return orientation;
    }

    private double averageInterventionsPerTeam(List<PlayedMatch> matches,
            ToIntFunction<VoluntaryInterventions> count) {
        return averageOf(matches, match -> count.applyAsInt(match.interventions()) / TEAMS_PER_MATCH);
    }

    private double measureFirstHalfGoalsShare(List<PlayedMatch> matches) {
        return measureShareOfFieldGoals(matches, PlayedMatch::fieldGoalsInFirstHalf);
    }

    private double measureLateGoalsShare(List<PlayedMatch> matches) {
        ToIntFunction<PlayedMatch> lateGoals = match -> match.fieldGoalsFromMinute(finalPhaseStartMinute);
        return measureShareOfFieldGoals(matches, lateGoals);
    }

    private double measureShareOfFieldGoals(List<PlayedMatch> matches, ToIntFunction<PlayedMatch> selectedGoals) {
        long allGoals = matches.stream().mapToLong(PlayedMatch::fieldGoals).sum();
        if (allGoals == 0) {
            return 0.0;
        }
        long chosenGoals = matches.stream().mapToLong(selectedGoals::applyAsInt).sum();
        return PERCENT * chosenGoals / allGoals;
    }

    private double averageContour(List<PlayedMatch> matches, ToIntFunction<ContourCounters> counter) {
        ToIntFunction<TeamStatistics> statistic = statistics -> counter.applyAsInt(statistics.contour());
        return averageOf(matches, match -> match.sumOfBothTeams(statistic));
    }

    private double averageOf(List<PlayedMatch> matches, ToDoubleFunction<PlayedMatch> measure) {
        return matches.stream().mapToDouble(measure).average().orElseThrow();
    }

    private double percentageOf(List<PlayedMatch> matches, Predicate<PlayedMatch> condition) {
        long matching = matches.stream().filter(condition).count();
        return PERCENT * matching / matches.size();
    }

    private double percentile(List<Double> values, double fraction) {
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        double position = fraction * (sorted.size() - 1);
        int lowerIndex = (int) Math.floor(position);
        int upperIndex = (int) Math.ceil(position);
        double lower = sorted.get(lowerIndex);
        double upper = sorted.get(upperIndex);
        return lower + (upper - lower) * (position - lowerIndex);
    }
}
