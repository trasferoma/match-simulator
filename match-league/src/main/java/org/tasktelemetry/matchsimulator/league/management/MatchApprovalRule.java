package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;

public final class MatchApprovalRule {

    private static final double WIN_SCORE = 1.0;
    private static final double DRAW_SCORE = 0.5;
    private static final double LOSS_SCORE = 0.0;

    private final SquadStrengthMeter strengthMeter;
    private final ExpectedResultModel expectedResultModel;
    private final MatchImpactProfile profile;

    public MatchApprovalRule(SquadStrengthMeter strengthMeter, ExpectedResultModel expectedResultModel,
            MatchImpactProfile profile) {
        this.strengthMeter = Objects.requireNonNull(strengthMeter, "strength meter must not be null");
        this.expectedResultModel = Objects.requireNonNull(expectedResultModel,
                "expected result model must not be null");
        this.profile = Objects.requireNonNull(profile, "match impact profile must not be null");
    }

    public Optional<ApprovalChange> ofLeagueMatch(League league, MatchResult result, String userTeam) {
        Objects.requireNonNull(league, "league must not be null");
        MatchOutcome outcome = outcomeOf(result, userTeam);
        boolean userAtHome = result.home().equals(userTeam);
        String opponent = userAtHome ? result.away() : result.home();
        int userGoals = userGoalsOf(result, userTeam);
        int opponentGoals = opponentGoalsOf(result, userTeam);
        double expectedScore = expectedScoreOf(league, userTeam, opponent, userAtHome);
        int deltaTenths = surpriseTenths(profile.leagueWeightTenths(), outcome, expectedScore);
        ApprovalReason reason = leagueReasonOf(outcome);
        String userGoalsText = String.valueOf(userGoals);
        String opponentGoalsText = String.valueOf(opponentGoals);
        List<String> arguments = List.of(opponent, userGoalsText, opponentGoalsText);
        return changeOf(reason, deltaTenths, arguments);
    }

    public Optional<ApprovalChange> ofCupTie(League league, CupTie tie, String userTeam) {
        Objects.requireNonNull(league, "league must not be null");
        MatchOutcome outcome = outcomeOf(tie, userTeam);
        boolean userAtHome = tie.home().equals(userTeam);
        String opponent = userAtHome ? tie.away() : tie.home();
        double expectedScore = expectedScoreOf(league, userTeam, opponent, userAtHome);
        int deltaTenths = surpriseTenths(profile.cupWeightTenths(), outcome, expectedScore);
        ApprovalReason reason = cupReasonOf(outcome);
        List<String> arguments = List.of(opponent);
        return changeOf(reason, deltaTenths, arguments);
    }

    public MatchOutcome outcomeOf(MatchResult result, String userTeam) {
        Objects.requireNonNull(result, "match result must not be null");
        requireUserPlays(result.home(), result.away(), userTeam);
        int userGoals = userGoalsOf(result, userTeam);
        int opponentGoals = opponentGoalsOf(result, userTeam);
        if (userGoals > opponentGoals) {
            return MatchOutcome.WON;
        }
        return userGoals == opponentGoals ? MatchOutcome.DRAWN : MatchOutcome.LOST;
    }

    public Optional<ApprovalChange> ofGoalMargin(MatchResult result, String userTeam) {
        int scored = userGoalsOf(result, userTeam);
        int conceded = opponentGoalsOf(result, userTeam);
        return ofGoalMargin(scored - conceded);
    }

    public Optional<ApprovalChange> ofGoalMargin(CupTie tie, String userTeam) {
        int homeMargin = tie.homeGoals() - tie.awayGoals();
        int userMargin = tie.home().equals(userTeam) ? homeMargin : -homeMargin;
        return ofGoalMargin(userMargin);
    }

    private Optional<ApprovalChange> ofGoalMargin(int userMargin) {
        int margin = Math.abs(userMargin);
        if (margin < ManagementProfile.GOAL_MARGIN_THRESHOLD) {
            return Optional.empty();
        }
        boolean won = userMargin > 0;
        ApprovalReason reason = won ? ApprovalReason.WIDE_WIN : ApprovalReason.HEAVY_LOSS;
        int impact = ManagementProfile.GOAL_MARGIN_IMPACT_TENTHS;
        int delta = won ? impact : -impact;
        String marginText = Integer.toString(margin);
        List<String> arguments = List.of(marginText);
        return changeOf(reason, delta, arguments);
    }

    public MatchOutcome outcomeOf(CupTie tie, String userTeam) {
        Objects.requireNonNull(tie, "cup tie must not be null");
        requireUserPlays(tie.home(), tie.away(), userTeam);
        return tie.winner().equals(userTeam) ? MatchOutcome.WON : MatchOutcome.LOST;
    }

    private int userGoalsOf(MatchResult result, String userTeam) {
        return result.home().equals(userTeam) ? result.homeGoals() : result.awayGoals();
    }

    private int opponentGoalsOf(MatchResult result, String userTeam) {
        return result.home().equals(userTeam) ? result.awayGoals() : result.homeGoals();
    }

    private double expectedScoreOf(League league, String userTeam, String opponent, boolean userAtHome) {
        double userStrength = strengthOfTeam(league, userTeam);
        double opponentStrength = strengthOfTeam(league, opponent);
        return expectedResultModel.expectedScore(userStrength, opponentStrength, userAtHome);
    }

    private double strengthOfTeam(League league, String teamName) {
        Squad squad = league.teamNamed(teamName).squad();
        return strengthMeter.strengthOf(squad);
    }

    private int surpriseTenths(int weightTenths, MatchOutcome outcome, double expectedScore) {
        double actualScore = scoreOf(outcome);
        double weightedSurprise = weightTenths * (actualScore - expectedScore);
        long rounded = Math.round(weightedSurprise);
        return Math.toIntExact(rounded);
    }

    private double scoreOf(MatchOutcome outcome) {
        return switch (outcome) {
            case WON -> WIN_SCORE;
            case DRAWN -> DRAW_SCORE;
            case LOST -> LOSS_SCORE;
        };
    }

    private ApprovalReason leagueReasonOf(MatchOutcome outcome) {
        return switch (outcome) {
            case WON -> ApprovalReason.MATCH_WON;
            case DRAWN -> ApprovalReason.MATCH_DRAWN;
            case LOST -> ApprovalReason.MATCH_LOST;
        };
    }

    private ApprovalReason cupReasonOf(MatchOutcome outcome) {
        return outcome == MatchOutcome.WON ? ApprovalReason.CUP_TIE_WON : ApprovalReason.CUP_TIE_LOST;
    }

    private Optional<ApprovalChange> changeOf(ApprovalReason reason, int deltaTenths, List<String> arguments) {
        if (deltaTenths == 0) {
            return Optional.empty();
        }
        ApprovalChange change = new ApprovalChange(reason, deltaTenths, arguments);
        return Optional.of(change);
    }

    private static void requireUserPlays(String home, String away, String userTeam) {
        Objects.requireNonNull(userTeam, "user team must not be null");
        if (!userTeam.equals(home) && !userTeam.equals(away)) {
            throw new IllegalArgumentException("the user team " + userTeam + " does not play in " + home + " - "
                    + away);
        }
    }
}
