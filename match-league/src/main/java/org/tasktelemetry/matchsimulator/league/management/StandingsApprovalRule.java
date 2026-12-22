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

    boolean seasonObjectiveReached(Season season, String userTeam) {
        League league = season.league();
        SeasonObjective objective = objectiveRule.objectiveOf(league, userTeam);
        int position = currentPositionOf(season, userTeam);
        return objective.isReachedBy(position);
    }

    public Optional<ApprovalChange> ofMatchSurprise(Season season, String userTeam, String opponent,
            MatchOutcome outcome, int previousRounds) {
        if (previousRounds < ManagementProfile.STANDINGS_SURPRISE_MIN_ROUNDS || outcome == MatchOutcome.DRAWN) {
            return Optional.empty();
        }
        League league = season.league();
        LeagueGroup group = groupOf(league, userTeam);
        if (!group.teamNames().contains(opponent)) {
            return Optional.empty();
        }
        Standings previousStandings = standingsCalculator.calculateThroughRound(season, group, previousRounds);
        int userPosition = positionOf(previousStandings, userTeam);
        int opponentPosition = positionOf(previousStandings, opponent);
        int rankGap = userPosition - opponentPosition;
        return surpriseChange(opponent, outcome, rankGap);
    }

    private Optional<ApprovalChange> surpriseChange(String opponent, MatchOutcome outcome, int rankGap) {
        boolean won = outcome == MatchOutcome.WON;
        int surprisingGap = won ? rankGap : -rankGap;
        if (surprisingGap < ManagementProfile.STANDINGS_SURPRISE_MIN_POSITIONS) {
            return Optional.empty();
        }
        ApprovalReason reason = won ? ApprovalReason.WIN_AGAINST_HIGHER_RANKED_OPPONENT
                : ApprovalReason.LOSS_AGAINST_LOWER_RANKED_OPPONENT;
        int impact = ManagementProfile.STANDINGS_SURPRISE_IMPACT_TENTHS;
        int delta = won ? impact : -impact;
        String gapText = Integer.toString(surprisingGap);
        List<String> arguments = List.of(opponent, gapText);
        ApprovalChange change = new ApprovalChange(reason, delta, arguments);
        return Optional.of(change);
    }

    private double influenceAfter(int closedRounds) {
        int roundsOfRamp = closedRounds - profile.roundsBeforeJudging();
        double rampProgress = (double) roundsOfRamp / profile.roundsToFullInfluence();
        return Math.min(FULL_INFLUENCE, rampProgress);
    }

    private int currentPositionOf(Season season, String userTeam) {
        League league = season.league();
        LeagueGroup group = groupOf(league, userTeam);
        Standings standings = standingsCalculator.calculate(season, group);
        return positionOf(standings, userTeam);
    }

    private int positionOf(Standings standings, String userTeam) {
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
