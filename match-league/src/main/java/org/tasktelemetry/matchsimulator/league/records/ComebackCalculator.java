package org.tasktelemetry.matchsimulator.league.records;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.ScoredGoal;

public class ComebackCalculator {

    public Comebacks comebacksOf(MatchSummary summary, MatchSide userSide) {
        Objects.requireNonNull(summary, "match summary must not be null");
        Objects.requireNonNull(userSide, "user side must not be null");
        if (summary.isSuspended()) {
            return Comebacks.none();
        }
        int lead = 0;
        int largestDeficit = 0;
        int largestAdvantage = 0;
        for (ScoredGoal goal : summary.goals()) {
            lead += leadChangeOf(goal, userSide);
            largestDeficit = Math.max(largestDeficit, -lead);
            largestAdvantage = Math.max(largestAdvantage, lead);
        }
        int made = lead >= 0 ? largestDeficit : 0;
        int conceded = lead <= 0 ? largestAdvantage : 0;
        return new Comebacks(made, conceded);
    }

    private int leadChangeOf(ScoredGoal goal, MatchSide userSide) {
        return goal.side() == userSide ? 1 : -1;
    }
}
