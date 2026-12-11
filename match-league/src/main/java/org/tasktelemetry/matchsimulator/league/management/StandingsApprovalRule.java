package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;

public final class StandingsApprovalRule {

    private static final double FULL_INFLUENCE = 1.0;

    private final SeasonObjectiveRule objectiveRule;
    private final StandingsCalculator standingsCalculator;
    private final StandingsImpactProfile profile;

    public StandingsApprovalRule(SeasonObjectiveRule objectiveRule, StandingsCalculator standingsCalculator,
            StandingsImpactProfile profile) {
        this.objectiveRule = Objects.requireNonNull(objectiveRule, "season objective rule must not be null");
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
        this.profile = Objects.requireNonNull(profile, "standings impact profile must not be null");
    }

    public Optional<ApprovalChange> ofStandings(Season season, String userTeam) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(userTeam, "user team must not be null");
        int closedRounds = season.closedRoundCount();
        if (closedRounds <= profile.roundsBeforeJudging()) {
            return Optional.empty();
        }
        double influence = influenceAfter(closedRounds);
        SeasonObjective objective = objectiveRule.objectiveOf(season.league(), userTeam);
        int currentPosition = currentPositionOf(season, userTeam);
        boolean targetReached = objective.isReachedBy(currentPosition);
        ApprovalReason reason = reasonOf(targetReached);
        int paceTenths = paceTenthsOf(targetReached);
        int deltaTenths = influencedPaceTenths(paceTenths, influence);
        if (deltaTenths == 0) {
            return Optional.empty();
        }
        String currentPositionText = String.valueOf(currentPosition);
        String targetPositionText = String.valueOf(objective.targetPosition());
        List<String> arguments = List.of(currentPositionText, targetPositionText);
        ApprovalChange change = new ApprovalChange(reason, deltaTenths, arguments);
        return Optional.of(change);
    }

    private double influenceAfter(int closedRounds) {
        int roundsOfRamp = closedRounds - profile.roundsBeforeJudging();
        double rampProgress = (double) roundsOfRamp / profile.roundsToFullInfluence();
        return Math.min(FULL_INFLUENCE, rampProgress);
    }

    private int currentPositionOf(Season season, String userTeam) {
        LeagueGroup group = groupOf(season.league(), userTeam);
        Standings standings = standingsCalculator.calculate(season, group);
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(userTeam))
                .mapToInt(StandingsRow::position)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + userTeam));
    }

    private LeagueGroup groupOf(League league, String userTeam) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(userTeam))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + userTeam));
    }

    private ApprovalReason reasonOf(boolean targetReached) {
        return targetReached ? ApprovalReason.STANDINGS_ON_TARGET : ApprovalReason.STANDINGS_BELOW_TARGET;
    }

    private int paceTenthsOf(boolean targetReached) {
        return targetReached ? profile.reachedPaceTenths() : profile.missedPaceTenths();
    }

    private int influencedPaceTenths(int paceTenths, double influence) {
        long rounded = Math.round(paceTenths * influence);
        return Math.toIntExact(rounded);
    }
}
