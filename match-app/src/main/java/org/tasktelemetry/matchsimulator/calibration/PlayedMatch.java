package org.tasktelemetry.matchsimulator.calibration;

import java.util.Objects;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.TeamStatistics;

public record PlayedMatch(String homeName, String awayName, MatchSummary summary,
        VoluntaryInterventions interventions, PassTally homePasses, PassTally awayPasses) {

    public PlayedMatch {
        Objects.requireNonNull(homeName, "home team name must not be null");
        Objects.requireNonNull(awayName, "away team name must not be null");
        Objects.requireNonNull(summary, "match summary must not be null");
        Objects.requireNonNull(interventions, "voluntary interventions must not be null");
        Objects.requireNonNull(homePasses, "home passes must not be null");
        Objects.requireNonNull(awayPasses, "away passes must not be null");
    }

    public int fieldGoals() {
        return summary.goals().size();
    }

    public int fieldGoalsFromMinute(int minute) {
        return (int) summary.goals().stream().filter(goal -> goal.time().minute() >= minute).count();
    }

    public int fieldGoalsInFirstHalf() {
        return (int) summary.goals().stream().filter(goal -> goal.time().period() == MatchPeriod.FIRST_HALF).count();
    }

    public Score score() {
        return summary.officialScore();
    }

    public int sumOfBothTeams(ToIntFunction<TeamStatistics> statistic) {
        int home = statistic.applyAsInt(summary.home());
        int away = statistic.applyAsInt(summary.away());
        return home + away;
    }

    public double sumOfBothTeamsAsDecimal(ToDoubleFunction<TeamStatistics> statistic) {
        double home = statistic.applyAsDouble(summary.home());
        double away = statistic.applyAsDouble(summary.away());
        return home + away;
    }
}
