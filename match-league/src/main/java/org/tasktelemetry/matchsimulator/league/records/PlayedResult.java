package org.tasktelemetry.matchsimulator.league.records;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.knockout.KnockoutResult;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;
import org.tasktelemetry.matchsimulator.league.simulation.UserMatch;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;

public record PlayedResult(int goalsFor, int goalsAgainst, boolean atHome, MatchCompetition competition,
        Optional<Boolean> shootoutWon) {

    public PlayedResult {
        Objects.requireNonNull(competition, "competition must not be null");
        Objects.requireNonNull(shootoutWon, "shootout outcome must not be null");
        requireGoalsNotNegative(goalsFor, goalsAgainst);
    }

    public static PlayedResult of(UserMatch match, MatchSummary summary) {
        Objects.requireNonNull(match, "user match must not be null");
        Objects.requireNonNull(summary, "match summary must not be null");
        MatchSide userSide = match.userSide();
        MatchSide opponentSide = userSide.opposite();
        Score officialScore = summary.officialScore();
        int goalsFor = officialScore.goalsOf(userSide);
        int goalsAgainst = officialScore.goalsOf(opponentSide);
        boolean atHome = userSide == MatchSide.HOME;
        MatchCompetition competition = match.competition();
        Optional<Boolean> shootoutWon = shootoutWonBy(userSide, summary);
        return new PlayedResult(goalsFor, goalsAgainst, atHome, competition, shootoutWon);
    }

    private static Optional<Boolean> shootoutWonBy(MatchSide side, MatchSummary summary) {
        Optional<KnockoutResult> knockout = summary.knockoutResult();
        return knockout
                .filter(KnockoutResult::hasShootout)
                .map(result -> result.winner() == side);
    }

    private static void requireGoalsNotNegative(int goalsFor, int goalsAgainst) {
        if (goalsFor < 0 || goalsAgainst < 0) {
            throw new IllegalArgumentException("goals must not be negative, were " + goalsFor + " and "
                    + goalsAgainst);
        }
    }
}
