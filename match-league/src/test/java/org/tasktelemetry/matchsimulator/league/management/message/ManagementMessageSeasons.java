package org.tasktelemetry.matchsimulator.league.management.message;

import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.CHARLIE;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.DELTA;

import java.util.ArrayList;
import java.util.List;

import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementSeasons;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;

final class ManagementMessageSeasons {

    static final List<String> TABLE_ALPHA_FIRST = List.of(ALPHA, BRAVO, CHARLIE, DELTA);

    private static final int OPENING_TENTHS = 500;

    private ManagementMessageSeasons() {
    }

    static Season afterRoundWithClosingChanges(League league, int closedRounds, List<ApprovalChange> changes) {
        Season season = ManagementSeasons.afterRounds(league, closedRounds, TABLE_ALPHA_FIRST);
        return withClosingChanges(season, changes);
    }

    static Season afterRoundOfUserResult(League league, int closedRounds, int userGoals, int opponentGoals) {
        String userTeam = league.userTeam().orElseThrow();
        Season baseline = ManagementSeasons.afterRounds(league, closedRounds, TABLE_ALPHA_FIRST);
        List<List<MatchResult>> rounds = new ArrayList<>(baseline.closedResults());
        List<MatchResult> lastRound = rounds.getLast().stream()
                .map(result -> withGoalsIfOfUser(result, userTeam, userGoals, opponentGoals))
                .toList();
        rounds.set(rounds.size() - 1, lastRound);
        return new Season(league, rounds);
    }

    static Season afterCupTurnsWithClosingChanges(League league, int closedRounds,
            List<CupTurnResult> closedTurns, List<ApprovalChange> changes) {
        Season season = ManagementSeasons.afterRoundsAndCupTurns(league, closedRounds, TABLE_ALPHA_FIRST,
                closedTurns);
        return withClosingChanges(season, changes);
    }

    static Season withClosingChanges(Season season, List<ApprovalChange> changes) {
        ManagementApproval approval = new ManagementApproval(OPENING_TENTHS, 0, 0, 0, changes, List.of());
        return ManagementSeasons.withApproval(season, approval);
    }

    static Season withApprovalBeforeTheClosing(Season season, int valueBeforeTenths, List<ApprovalChange> changes) {
        int appliedTenths = changes.stream()
                .mapToInt(ApprovalChange::deltaTenths)
                .sum();
        int valueTenths = valueBeforeTenths + appliedTenths;
        ManagementApproval approval = new ManagementApproval(valueTenths, 0, 0, appliedTenths, changes, List.of());
        return ManagementSeasons.withApproval(season, approval);
    }

    private static MatchResult withGoalsIfOfUser(MatchResult result, String userTeam, int userGoals,
            int opponentGoals) {
        boolean userAtHome = result.home().equals(userTeam);
        boolean userAway = result.away().equals(userTeam);
        if (!userAtHome && !userAway) {
            return result;
        }
        int homeGoals = userAtHome ? userGoals : opponentGoals;
        int awayGoals = userAtHome ? opponentGoals : userGoals;
        return new MatchResult(result.round(), result.home(), result.away(), homeGoals, awayGoals);
    }
}
