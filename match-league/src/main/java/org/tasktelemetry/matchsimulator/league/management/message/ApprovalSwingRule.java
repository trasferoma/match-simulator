package org.tasktelemetry.matchsimulator.league.management.message;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;

public final class ApprovalSwingRule {

    private final ApprovalLevelClassifier classifier;
    private final ManagementMessageProfile messageProfile;

    public ApprovalSwingRule(ApprovalLevelClassifier classifier, ManagementMessageProfile messageProfile) {
        this.classifier = Objects.requireNonNull(classifier, "approval level classifier must not be null");
        this.messageProfile = Objects.requireNonNull(messageProfile, "management message profile must not be null");
    }

    Optional<ManagementMessage> ofLastClosedRound(Season season, String userTeam) {
        List<List<MatchResult>> closedRounds = season.closedResults();
        if (closedRounds.isEmpty()) {
            return Optional.empty();
        }
        List<MatchResult> lastRound = closedRounds.getLast();
        Optional<MatchResult> userResult = lastRound.stream()
                .filter(result -> isPlayedBy(result, userTeam))
                .findFirst();
        return userResult.flatMap(result -> messageAboutResult(season, result, userTeam));
    }

    Optional<ManagementMessage> ofLastClosedCupTurn(Season season, String userTeam) {
        List<CupTurnResult> closedTurns = season.cup().closedTurns();
        if (closedTurns.isEmpty()) {
            return Optional.empty();
        }
        CupTurnResult lastTurn = closedTurns.getLast();
        Optional<CupTie> userTie = lastTurn.ties().stream()
                .filter(tie -> isPlayedBy(tie, userTeam))
                .findFirst();
        return userTie.flatMap(tie -> messageAboutTie(season, tie, userTeam));
    }

    private Optional<ManagementMessage> messageAboutResult(Season season, MatchResult result, String userTeam) {
        String opponent = opponentOf(result, userTeam);
        int userGoals = userGoalsOf(result, userTeam);
        int opponentGoals = opponentGoalsOf(result, userTeam);
        List<String> arguments = argumentsOf(opponent, userGoals, opponentGoals);
        ManagementApproval approval = season.managementApproval();
        return messageOfTheTotal(approval, arguments);
    }

    private Optional<ManagementMessage> messageAboutTie(Season season, CupTie tie, String userTeam) {
        String opponent = opponentOf(tie, userTeam);
        int userGoals = userGoalsOf(tie, userTeam);
        int opponentGoals = opponentGoalsOf(tie, userTeam);
        List<String> arguments = argumentsOf(opponent, userGoals, opponentGoals);
        ManagementApproval approval = season.managementApproval();
        return messageOfTheTotal(approval, arguments);
    }

    private Optional<ManagementMessage> messageOfTheTotal(ManagementApproval approval, List<String> arguments) {
        List<ApprovalChange> changes = approval.lastClosingChanges();
        int totalTenths = totalOfTheResult(changes);
        int minTenths = messageProfile.swing().minTenths();
        if (Math.abs(totalTenths) < minTenths) {
            return Optional.empty();
        }
        ApprovalLevel level = classifier.levelBeforeTheLastClosing(approval);
        ManagementMessageReason reason = totalTenths > 0 ? riseReasonOf(level) : dropReasonOf(level);
        ManagementMessage message = new ManagementMessage(reason, arguments);
        return Optional.of(message);
    }

    private int totalOfTheResult(List<ApprovalChange> changes) {
        return changes.stream()
                .filter(this::isConsequenceOfTheResult)
                .mapToInt(ApprovalChange::deltaTenths)
                .sum();
    }

    private boolean isConsequenceOfTheResult(ApprovalChange change) {
        ApprovalReason reason = change.reason();
        return switch (reason) {
            case MATCH_WON, MATCH_DRAWN, MATCH_LOST, CUP_TIE_WON, CUP_TIE_LOST, WIDE_WIN, HEAVY_LOSS,
                    WIN_AGAINST_HIGHER_RANKED_OPPONENT, LOSS_AGAINST_LOWER_RANKED_OPPONENT, WIN_STREAK,
                    LOSS_STREAK, STANDINGS_BELOW_TARGET, STANDINGS_ON_TARGET -> true;
            case CUP_TARGET_ABOVE, CUP_TARGET_ON, CUP_TARGET_BELOW, CUP_FINAL_REACHED, CUP_WON, PROMOTION,
                    RELEGATION, SEASON_CONFIRMATION, SEASON_OBJECTIVES_FLOOR, FINANCES_LOW, FINANCES_NEGATIVE,
                    SCORERS_WINNER, SCORERS_PODIUM, GOALKEEPERS_WINNER, GOALKEEPERS_PODIUM -> false;
        };
    }

    private ManagementMessageReason riseReasonOf(ApprovalLevel level) {
        return switch (level) {
            case LOW -> ManagementMessageReason.RISE_AT_LOW_APPROVAL;
            case MEDIUM -> ManagementMessageReason.RISE_AT_MEDIUM_APPROVAL;
            case HIGH -> ManagementMessageReason.RISE_AT_HIGH_APPROVAL;
        };
    }

    private ManagementMessageReason dropReasonOf(ApprovalLevel level) {
        return switch (level) {
            case LOW -> ManagementMessageReason.DROP_AT_LOW_APPROVAL;
            case MEDIUM -> ManagementMessageReason.DROP_AT_MEDIUM_APPROVAL;
            case HIGH -> ManagementMessageReason.DROP_AT_HIGH_APPROVAL;
        };
    }

    private List<String> argumentsOf(String opponent, int userGoals, int opponentGoals) {
        String userGoalsText = String.valueOf(userGoals);
        String opponentGoalsText = String.valueOf(opponentGoals);
        return List.of(opponent, userGoalsText, opponentGoalsText);
    }

    private boolean isPlayedBy(MatchResult result, String team) {
        return result.home().equals(team) || result.away().equals(team);
    }

    private boolean isPlayedBy(CupTie tie, String team) {
        return tie.home().equals(team) || tie.away().equals(team);
    }

    private int userGoalsOf(MatchResult result, String userTeam) {
        return result.home().equals(userTeam) ? result.homeGoals() : result.awayGoals();
    }

    private int opponentGoalsOf(MatchResult result, String userTeam) {
        return result.home().equals(userTeam) ? result.awayGoals() : result.homeGoals();
    }

    private String opponentOf(MatchResult result, String userTeam) {
        return result.home().equals(userTeam) ? result.away() : result.home();
    }

    private int userGoalsOf(CupTie tie, String userTeam) {
        return tie.home().equals(userTeam) ? tie.homeGoals() : tie.awayGoals();
    }

    private int opponentGoalsOf(CupTie tie, String userTeam) {
        return tie.home().equals(userTeam) ? tie.awayGoals() : tie.homeGoals();
    }

    private String opponentOf(CupTie tie, String userTeam) {
        return tie.home().equals(userTeam) ? tie.away() : tie.home();
    }
}
