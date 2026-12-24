package org.tasktelemetry.matchsimulator.league.management.message;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;

public final class PositionUpsetRule {

    private final StandingsCalculator standingsCalculator;
    private final ApprovalLevelClassifier classifier;
    private final ManagementMessageProfile messageProfile;

    public PositionUpsetRule(StandingsCalculator standingsCalculator, ApprovalLevelClassifier classifier,
            ManagementMessageProfile messageProfile) {
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
        this.classifier = Objects.requireNonNull(classifier, "approval level classifier must not be null");
        this.messageProfile = Objects.requireNonNull(messageProfile, "management message profile must not be null");
    }

    Optional<ManagementMessage> ofLastClosedRound(Season season, String userTeam) {
        int roundsBeforeTheMatch = season.closedRoundCount() - 1;
        if (!hasEnoughRounds(roundsBeforeTheMatch)) {
            return Optional.empty();
        }
        Optional<MatchResult> userResult = userResultOfLastRound(season, userTeam);
        return userResult.flatMap(result -> messageAboutResult(season, result, userTeam, roundsBeforeTheMatch));
    }

    boolean lostLastRoundToFarHigher(Season season, String userTeam) {
        int roundsBeforeTheMatch = season.closedRoundCount() - 1;
        if (!hasEnoughRounds(roundsBeforeTheMatch)) {
            return false;
        }
        Optional<MatchResult> userResult = userResultOfLastRound(season, userTeam);
        return userResult.filter(result -> isLossToFarHigher(season, result, userTeam, roundsBeforeTheMatch))
                .isPresent();
    }

    private boolean hasEnoughRounds(int roundsBeforeTheMatch) {
        return roundsBeforeTheMatch >= messageProfile.positionUpset().minRounds();
    }

    private boolean isLossToFarHigher(Season season, MatchResult result, String userTeam,
            int roundsBeforeTheMatch) {
        int gapBeforeTheMatch = positionGapBeforeTheMatch(season, result, userTeam, roundsBeforeTheMatch);
        int minGap = messageProfile.positionUpset().minGap();
        return isLostBy(result, userTeam) && gapBeforeTheMatch >= minGap;
    }

    private Optional<ManagementMessage> messageAboutResult(Season season, MatchResult result, String userTeam,
            int roundsBeforeTheMatch) {
        int gapBeforeTheMatch = positionGapBeforeTheMatch(season, result, userTeam, roundsBeforeTheMatch);
        int minGap = messageProfile.positionUpset().minGap();
        boolean userHasNotLost = !isLostBy(result, userTeam);
        boolean unbeatenByFarHigher = userHasNotLost && gapBeforeTheMatch >= minGap;
        boolean lostToFarLower = !userHasNotLost && gapBeforeTheMatch <= -minGap;
        if (!unbeatenByFarHigher && !lostToFarLower) {
            return Optional.empty();
        }
        ManagementApproval approval = season.managementApproval();
        ApprovalLevel level = classifier.levelBeforeTheLastClosing(approval);
        ManagementMessageReason reason = unbeatenByFarHigher ? unbeatenByHigherReasonOf(level)
                : lostToLowerReasonOf(level);
        ManagementMessage message = positionMessage(reason, result, userTeam);
        return Optional.of(message);
    }

    private int positionGapBeforeTheMatch(Season season, MatchResult result, String userTeam,
            int roundsBeforeTheMatch) {
        League league = season.league();
        LeagueGroup group = groupOf(league, userTeam);
        Standings standingsBeforeTheMatch = standingsCalculator.calculateThroughRound(season, group,
                roundsBeforeTheMatch);
        String opponent = opponentOf(result, userTeam);
        int opponentPosition = positionOf(standingsBeforeTheMatch, opponent);
        int userPosition = positionOf(standingsBeforeTheMatch, userTeam);
        return userPosition - opponentPosition;
    }

    private ManagementMessage positionMessage(ManagementMessageReason reason, MatchResult result, String userTeam) {
        String opponent = opponentOf(result, userTeam);
        int userGoals = userGoalsOf(result, userTeam);
        int opponentGoals = opponentGoalsOf(result, userTeam);
        String userGoalsText = String.valueOf(userGoals);
        String opponentGoalsText = String.valueOf(opponentGoals);
        List<String> arguments = List.of(opponent, userGoalsText, opponentGoalsText);
        return new ManagementMessage(reason, arguments);
    }

    private ManagementMessageReason unbeatenByHigherReasonOf(ApprovalLevel level) {
        return switch (level) {
            case LOW -> ManagementMessageReason.UNBEATEN_BY_HIGHER_AT_LOW_APPROVAL;
            case MEDIUM -> ManagementMessageReason.UNBEATEN_BY_HIGHER_AT_MEDIUM_APPROVAL;
            case HIGH -> ManagementMessageReason.UNBEATEN_BY_HIGHER_AT_HIGH_APPROVAL;
        };
    }

    private ManagementMessageReason lostToLowerReasonOf(ApprovalLevel level) {
        return switch (level) {
            case LOW -> ManagementMessageReason.LOST_TO_LOWER_AT_LOW_APPROVAL;
            case MEDIUM -> ManagementMessageReason.LOST_TO_LOWER_AT_MEDIUM_APPROVAL;
            case HIGH -> ManagementMessageReason.LOST_TO_LOWER_AT_HIGH_APPROVAL;
        };
    }

    private Optional<MatchResult> userResultOfLastRound(Season season, String userTeam) {
        List<List<MatchResult>> closedRounds = season.closedResults();
        List<MatchResult> lastRound = closedRounds.getLast();
        return lastRound.stream()
                .filter(result -> isPlayedBy(result, userTeam))
                .findFirst();
    }

    private boolean isPlayedBy(MatchResult result, String team) {
        return result.home().equals(team) || result.away().equals(team);
    }

    private boolean isLostBy(MatchResult result, String userTeam) {
        return userGoalsOf(result, userTeam) < opponentGoalsOf(result, userTeam);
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

    private LeagueGroup groupOf(League league, String team) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(team))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + team));
    }

    private int positionOf(Standings standings, String team) {
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(team))
                .mapToInt(StandingsRow::position)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + team));
    }
}
