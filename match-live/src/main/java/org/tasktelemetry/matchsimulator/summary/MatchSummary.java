package org.tasktelemetry.matchsimulator.summary;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysis;

public record MatchSummary(List<ScoredGoal> goals, TeamStatistics home, TeamStatistics away,
        Suspension suspension, List<MatchIncident> incidents, List<TimedOccurrence> occurrences,
        KnockoutResult knockoutOutcome, MatchRatings ratings, MatchTallies tallies,
        MatchAnalysis matchAnalysis) {

    private static final List<MatchIncident> NO_INCIDENTS = List.of();
    private static final List<TimedOccurrence> NO_OCCURRENCES = List.of();
    private static final KnockoutResult NOT_A_KNOCKOUT = null;
    private static final List<PlayerRating> NO_PLAYER_RATINGS = List.of();
    private static final MatchRatings NO_RATINGS = new MatchRatings(NO_PLAYER_RATINGS, NO_PLAYER_RATINGS);
    private static final MatchTallies NO_TALLIES = MatchTallies.none();
    private static final MatchAnalysis NO_ANALYSIS = null;

    public MatchSummary {
        Objects.requireNonNull(goals, "goals must not be null");
        Objects.requireNonNull(home, "home statistics must not be null");
        Objects.requireNonNull(away, "away statistics must not be null");
        Objects.requireNonNull(incidents, "incidents must not be null");
        Objects.requireNonNull(occurrences, "occurrences must not be null");
        Objects.requireNonNull(ratings, "ratings must not be null");
        Objects.requireNonNull(tallies, "tallies must not be null");
        goals = List.copyOf(goals);
        incidents = List.copyOf(incidents);
        occurrences = List.copyOf(occurrences);
    }

    public MatchSummary(List<ScoredGoal> goals, TeamStatistics home, TeamStatistics away, Suspension suspension,
            List<MatchIncident> incidents, List<TimedOccurrence> occurrences, KnockoutResult knockoutOutcome,
            MatchRatings ratings, MatchTallies tallies) {
        this(goals, home, away, suspension, incidents, occurrences, knockoutOutcome, ratings, tallies, NO_ANALYSIS);
    }

    public MatchSummary(List<ScoredGoal> goals, TeamStatistics home, TeamStatistics away, Suspension suspension,
            List<MatchIncident> incidents, List<TimedOccurrence> occurrences, KnockoutResult knockoutOutcome,
            MatchRatings ratings) {
        this(goals, home, away, suspension, incidents, occurrences, knockoutOutcome, ratings, NO_TALLIES);
    }

    public MatchSummary(List<ScoredGoal> goals, TeamStatistics home, TeamStatistics away, Suspension suspension,
            List<MatchIncident> incidents, List<TimedOccurrence> occurrences, KnockoutResult knockoutOutcome) {
        this(goals, home, away, suspension, incidents, occurrences, knockoutOutcome, NO_RATINGS);
    }

    public MatchSummary(List<ScoredGoal> goals, TeamStatistics home, TeamStatistics away, Suspension suspension,
            List<MatchIncident> incidents, List<TimedOccurrence> occurrences) {
        this(goals, home, away, suspension, incidents, occurrences, NOT_A_KNOCKOUT);
    }

    public MatchSummary(List<ScoredGoal> goals, TeamStatistics home, TeamStatistics away, Suspension suspension,
            List<MatchIncident> incidents) {
        this(goals, home, away, suspension, incidents, NO_OCCURRENCES);
    }

    public MatchSummary(List<ScoredGoal> goals, TeamStatistics home, TeamStatistics away, Suspension suspension) {
        this(goals, home, away, suspension, NO_INCIDENTS);
    }

    public MatchSummary(List<ScoredGoal> goals, TeamStatistics home, TeamStatistics away) {
        this(goals, home, away, null);
    }

    public MatchSummary withKnockoutResult(KnockoutResult result) {
        Objects.requireNonNull(result, "knockout result must not be null");
        return new MatchSummary(goals, home, away, suspension, incidents, occurrences, result, ratings, tallies,
                matchAnalysis);
    }

    public MatchSummary withRatings(MatchRatings newRatings) {
        Objects.requireNonNull(newRatings, "ratings must not be null");
        return new MatchSummary(goals, home, away, suspension, incidents, occurrences, knockoutOutcome, newRatings,
                tallies, matchAnalysis);
    }

    public MatchSummary withTallies(MatchTallies newTallies) {
        Objects.requireNonNull(newTallies, "tallies must not be null");
        return new MatchSummary(goals, home, away, suspension, incidents, occurrences, knockoutOutcome, ratings,
                newTallies, matchAnalysis);
    }

    public MatchSummary withAnalysis(MatchAnalysis analysis) {
        Objects.requireNonNull(analysis, "analysis must not be null");
        return new MatchSummary(goals, home, away, suspension, incidents, occurrences, knockoutOutcome, ratings,
                tallies, analysis);
    }

    public boolean isSuspended() {
        return suspension != null;
    }

    public Optional<KnockoutResult> knockoutResult() {
        return Optional.ofNullable(knockoutOutcome);
    }

    public Optional<MatchAnalysis> analysis() {
        return Optional.ofNullable(matchAnalysis);
    }

    public Optional<Score> shootoutScore() {
        return knockoutResult()
                .filter(KnockoutResult::hasShootout)
                .map(this::shootoutScoreOf);
    }

    public Score fieldScore() {
        int homeGoals = countGoalsBy(MatchSide.HOME);
        int awayGoals = countGoalsBy(MatchSide.AWAY);
        return new Score(homeGoals, awayGoals);
    }

    public Score officialScore() {
        if (isSuspended()) {
            return suspension.officialScore();
        }
        return fieldScore();
    }

    public TeamStatistics statisticsOf(MatchSide side) {
        return switch (side) {
            case HOME -> home;
            case AWAY -> away;
        };
    }

    public double possessionShareOf(MatchSide side) {
        int totalSeconds = home.possessionSeconds() + away.possessionSeconds();
        if (totalSeconds == 0) {
            return 0.0;
        }
        int sideSeconds = statisticsOf(side).possessionSeconds();
        return (double) sideSeconds / totalSeconds;
    }

    private Score shootoutScoreOf(KnockoutResult result) {
        return new Score(result.homeShootoutGoals(), result.awayShootoutGoals());
    }

    private int countGoalsBy(MatchSide side) {
        return (int) goals.stream().filter(goal -> goal.side() == side).count();
    }
}
